package com.curso.services;

import com.curso.cadastro.BrasilApiCnpjClient;
import com.curso.domains.Corretora;
import com.curso.domains.Usuario;
import com.curso.domains.dtos.InvestimentoDTOs.*;
import com.curso.domains.enums.*;
import com.curso.repositories.*;
import com.curso.services.exceptions.ConflitoException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import java.time.Instant;
import java.util.*;
import java.util.stream.Stream;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class CorretoraFronteirasUnitTest {
    private final CorretoraRepository repo = mock(CorretoraRepository.class);
    private final UsuarioAtualService atual = mock(UsuarioAtualService.class);
    private final BrasilApiCnpjClient fonte = mock(BrasilApiCnpjClient.class);
    private final TransacaoRepository transacoes = mock(TransacaoRepository.class);
    private final CorretoraService service = new CorretoraService(repo, atual, fonte, transacoes);
    private final Usuario usuario = new Usuario(7L, "Teste", "teste@local.invalid", "77777777777", "hash");
    private static final Instant INSTANTE = Instant.parse("2026-11-17T12:00:00Z");
    private static final String CNPJ = "19131243000197";

    @Test
    void cadastroAusenteOuCnpjInvalidoNaoConsultaFonteNemBanco() {
        assertThatThrownBy(() -> service.cadastrar(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.cadastrar(new CorretoraRequest("123", Mercado.BR, null)))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(repo, atual, fonte, transacoes);
    }

    @Test
    void listagemOcultaRegistrosRemovidosEPreservaOsAtivosDaConta() {
        when(atual.obter()).thenReturn(usuario);
        var ativa = verificada(); var removida = verificada(); removida.remover();
        when(repo.findByUsuarioIdOrderByNomeAscIdAsc(7L)).thenReturn(List.of(ativa, removida));
        assertThat(service.listar()).hasSize(1).allSatisfy(dto -> {
            assertThat(dto.removida()).isFalse(); assertThat(dto.id()).isEqualTo(8L);
        });
    }

    @Test
    void registroRemovidoPodeSerRestauradoMantendoIdentidadeECodigo() {
        when(atual.bloquear()).thenReturn(usuario);
        var removida = verificada(); removida.remover();
        String codigo = removida.getCodigo();
        when(repo.findByUsuarioIdAndCnpj(7L, CNPJ)).thenReturn(Optional.of(removida));
        when(fonte.consultar(CNPJ)).thenReturn(new CnpjResponse(CNPJ, "Razao atualizada", "ATIVA", true, INSTANTE));
        when(repo.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
        var resultado = service.cadastrar(new CorretoraRequest(CNPJ, Mercado.USA, null));
        assertThat(resultado.id()).isEqualTo(8L); assertThat(resultado.codigo()).isEqualTo(codigo);
        assertThat(resultado.nome()).isEqualTo("Razao atualizada"); assertThat(resultado.removida()).isFalse();
        assertThat(resultado.verificadoEm()).isEqualTo(INSTANTE);
        verify(repo).saveAndFlush(same(removida));
    }

    @Test
    void cnpjJaVinculadoARegistroRemovidoNaoPodeSerFundidoComOutroLegado() {
        when(atual.bloquear()).thenReturn(usuario);
        var removida = verificada(); removida.remover();
        when(repo.findByUsuarioIdAndCnpj(7L, CNPJ)).thenReturn(Optional.of(removida));
        assertThatThrownBy(() -> service.cadastrar(new CorretoraRequest(CNPJ, Mercado.BR, 99L)))
                .isInstanceOf(ConflitoException.class);
        verifyNoInteractions(fonte); verify(repo, never()).saveAndFlush(any());
    }

    @Test
    void regularizacaoNaoSobrescreveCorretoraJaVerificada() {
        when(atual.bloquear()).thenReturn(usuario);
        when(repo.findByIdAndUsuarioId(8L, 7L)).thenReturn(Optional.of(verificada()));
        assertThatThrownBy(() -> service.cadastrar(new CorretoraRequest(CNPJ, Mercado.BR, 8L)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("já possui cadastro verificado");
        verifyNoInteractions(fonte); verify(repo, never()).saveAndFlush(any());
    }

    @ParameterizedTest
    @MethodSource("semAptidaoParaCompra")
    void compraExigeCorretoraAtivaVerificadaENaoRemovida(Corretora corretora) {
        when(atual.obter()).thenReturn(usuario);
        when(repo.findByIdAndUsuarioId(8L, 7L)).thenReturn(Optional.of(corretora));
        assertThatThrownBy(() -> service.obterParaOperacao(8L, TipoTransacao.COMPRA))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("antes de comprar");
        verifyNoInteractions(fonte, transacoes);
    }

    @ParameterizedTest
    @MethodSource("semAptidaoParaCompra")
    void vendaDeSaldoExistenteNaoExigeNovaRegularizacao(Corretora corretora) {
        when(atual.obter()).thenReturn(usuario);
        when(repo.findByIdAndUsuarioId(8L, 7L)).thenReturn(Optional.of(corretora));
        assertThat(service.obterParaOperacao(8L, TipoTransacao.VENDA)).isSameAs(corretora);
        verifyNoInteractions(fonte, transacoes);
    }

    @Test
    void exclusaoDeCorretoraAlheiaNaoExcluiOperacoes() {
        when(atual.bloquear()).thenReturn(usuario);
        assertThatThrownBy(() -> service.remover(99L)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(transacoes); verify(repo, never()).delete(any());
    }

    static Stream<Corretora> semAptidaoParaCompra() {
        var removida = verificada(); removida.remover();
        var inativa = new Corretora(8L, "INATIVA", "Inativa", false, false); inativa.regularizar(CNPJ, "Inativa", false, INSTANTE);
        var legada = new Corretora(8L, "LEGADA", "Legada", true, true);
        var semCnpj = new Corretora(8L, "SEM-CNPJ", "Sem CNPJ", true, false);
        var semData = new Corretora(8L, "SEM-DATA", "Sem data", true, false); semData.regularizar(CNPJ, "Sem data", true, null);
        return Stream.of(removida, inativa, legada, semCnpj, semData);
    }
    private static Corretora verificada() {
        var c = new Corretora(8L, "CODIGO-ESTAVEL", "Razao inicial", true, false);
        c.regularizar(CNPJ, "Razao inicial", true, INSTANTE); return c;
    }
}
