package com.curso.services;

import com.curso.cotacao.*;
import com.curso.domains.*;
import com.curso.domains.dtos.InvestimentoDTOs.TransacaoRequest;
import com.curso.domains.enums.*;
import com.curso.repositories.*;
import com.curso.services.exceptions.RegraNegocioException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.stream.Stream;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class TransacaoFronteirasUnitTest {
    private final TransacaoRepository repo = mock(TransacaoRepository.class);
    private final AtivoRepository ativos = mock(AtivoRepository.class);
    private final UsuarioAtualService atual = mock(UsuarioAtualService.class);
    private final CotacaoOrchestrator cotacoes = mock(CotacaoOrchestrator.class);
    private final CorretoraService corretoras = mock(CorretoraService.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-17T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    private final TransacaoService service = new TransacaoService(repo, ativos, atual, new CalculadoraPosicao(), cotacoes, corretoras, clock);
    private final Usuario usuario = new Usuario(1L, "Teste", "teste@local.invalid", "12345678901", "hash");
    private final Corretora corretora = new Corretora(10L, "CODIGO", "Corretora", true, false);
    private final Ativo ativo = new Ativo(2L, "PETR4", "Petrobras", "B3");
    private final LocalDateTime data = LocalDateTime.of(2026, 11, 17, 10, 0);

    @ParameterizedTest
    @MethodSource("entradasInvalidas")
    void operacaoInvalidaNaoBloqueiaContaNemConsultaFontesOuGrava(TransacaoRequest entrada) {
        assertThatThrownBy(() -> service.registrar(entrada)).isInstanceOf(RegraNegocioException.class);
        verifyNoInteractions(repo, ativos, atual, cotacoes, corretoras);
    }

    static Stream<TransacaoRequest> entradasInvalidas() {
        List<TransacaoRequest> entradas = new ArrayList<>(); entradas.add(null);
        entradas.add(new TransacaoRequest("PETR4", 10L, null, BigDecimal.ONE, BigDecimal.TEN, Mercado.BR));
        for (Long id : Arrays.asList(null, 0L, -1L))
            entradas.add(new TransacaoRequest("PETR4", id, TipoTransacao.COMPRA, BigDecimal.ONE, BigDecimal.TEN, Mercado.BR));
        for (BigDecimal valor : Arrays.asList(null, BigDecimal.ZERO, new BigDecimal("-0.000001"),
                new BigDecimal("1.0000001"), new BigDecimal("10000000000000"))) {
            entradas.add(new TransacaoRequest("PETR4", 10L, TipoTransacao.COMPRA, valor, BigDecimal.TEN, Mercado.BR));
            entradas.add(new TransacaoRequest("PETR4", 10L, TipoTransacao.COMPRA, BigDecimal.ONE, valor, Mercado.BR));
        }
        return entradas.stream();
    }

    @ParameterizedTest
    @CsvSource({"0.000001,0.000001", "9999999999999.999999,1", "1,9999999999999.999999"})
    void quantidadeEPrecoNosLimitesSaoPreservados(String quantidade, String preco) {
        prepararCompra(ativo);
        var resultado = service.registrar(new TransacaoRequest("PETR4", 10L, TipoTransacao.COMPRA,
                new BigDecimal(quantidade), new BigDecimal(preco), Mercado.BR));
        assertThat(resultado.quantidade()).isEqualByComparingTo(quantidade);
        assertThat(resultado.valorUnitario()).isEqualByComparingTo(preco);
        assertThat(resultado.dataOperacao()).isEqualTo(LocalDateTime.of(2026, 11, 17, 12, 0));
        verify(repo).save(any());
    }

    @ParameterizedTest
    @EnumSource(Mercado.class)
    void ativoNovoRecebeMoedaDoMercadoESalvaPrecoInformado(Mercado mercado) {
        String simbolo = mercado == Mercado.BR ? "PETR4" : "AAPL";
        String moeda = mercado == Mercado.BR ? "BRL" : "USD";
        String bolsa = mercado == Mercado.BR ? "B3" : "NASDAQ";
        Ativo novo = new Ativo(2L, simbolo, "Empresa", bolsa, moeda);
        when(atual.bloquear()).thenReturn(usuario);
        when(corretoras.obterParaOperacao(10L, TipoTransacao.COMPRA)).thenReturn(corretora);
        when(cotacoes.buscar(simbolo)).thenReturn(new CotacaoAtual(simbolo, "Empresa", bolsa, new BigDecimal("30"), FonteCotacao.BRAPI, moeda));
        if (mercado == Mercado.BR) when(ativos.obterOuCriar(simbolo, "Empresa", bolsa)).thenReturn(novo);
        else when(ativos.obterOuCriar(simbolo, "Empresa", bolsa, moeda)).thenReturn(novo);
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
        var resultado = service.registrar(new TransacaoRequest(simbolo, 10L, TipoTransacao.COMPRA,
                BigDecimal.ONE, new BigDecimal("25"), mercado));
        assertThat(resultado.simbolo()).isEqualTo(simbolo); assertThat(resultado.moeda()).isEqualTo(moeda);
        assertThat(resultado.valorUnitario()).isEqualByComparingTo("25");
        verify(cotacoes).buscar(simbolo); verify(repo).save(any());
    }

    @Test
    void moedaIncompativelEmAtivoNovoImpedeCadastroECompra() {
        when(atual.bloquear()).thenReturn(usuario);
        when(corretoras.obterParaOperacao(10L, TipoTransacao.COMPRA)).thenReturn(corretora);
        when(cotacoes.buscar("PETR4")).thenReturn(new CotacaoAtual("PETR4", "Petrobras", "B3", BigDecimal.TEN, FonteCotacao.BRAPI));
        assertThatThrownBy(() -> service.registrar(new TransacaoRequest("PETR4", 10L, TipoTransacao.COMPRA,
                BigDecimal.ONE, BigDecimal.TEN, Mercado.USA))).isInstanceOf(RegraNegocioException.class);
        verify(ativos, never()).obterOuCriar(any(), any(), any());
        verify(ativos, never()).obterOuCriar(any(), any(), any(), any()); verifyNoInteractions(repo);
    }

    @Test
    void saldoDeOutraCorretoraNaoAutorizaVendaNaCorretoraSelecionada() {
        prepararCompra(ativo);
        var outra = new Corretora(20L, "OUTRA", "Outra corretora", true, false);
        when(corretoras.obterParaOperacao(10L, TipoTransacao.VENDA)).thenReturn(corretora);
        when(repo.findForUpdate(1L, 2L)).thenReturn(List.of(
                transacao(1L, corretora, TipoTransacao.COMPRA, "5", "10", data),
                transacao(2L, outra, TipoTransacao.COMPRA, "10", "10", data)));
        assertThatThrownBy(() -> service.registrar(new TransacaoRequest("PETR4", 10L, TipoTransacao.VENDA,
                new BigDecimal("6"), BigDecimal.TEN, Mercado.BR))).isInstanceOf(RegraNegocioException.class);
        verify(repo, never()).save(any());
    }

    @Test
    void posicaoZeradaSaiDasVisoesENaoConsomeCotacao() {
        when(atual.obter()).thenReturn(usuario);
        when(repo.findByUsuarioIdOrderByDataOperacaoAscIdAsc(1L)).thenReturn(List.of(
                transacao(1L, corretora, TipoTransacao.COMPRA, "1", "10", data),
                transacao(2L, corretora, TipoTransacao.VENDA, "1", "12", data.plusHours(1))));
        assertThat(service.posicoes()).isEmpty(); assertThat(service.posicoesPorCorretora()).isEmpty();
        assertThat(service.avaliar()).isEmpty(); verifyNoInteractions(cotacoes);
    }

    @Test
    void custoArredondadoParaZeroNaoProvocaDivisaoPorZeroNaAvaliacao() {
        when(atual.obter()).thenReturn(usuario);
        when(repo.findByUsuarioIdOrderByDataOperacaoAscIdAsc(1L)).thenReturn(List.of(
                transacao(1L, corretora, TipoTransacao.COMPRA, "1", "0.000001", data)));
        when(cotacoes.buscar("PETR4")).thenReturn(new CotacaoAtual("PETR4", "Petrobras", "B3", BigDecimal.TEN, FonteCotacao.BRAPI));
        var resultado = service.avaliar().get(0);
        assertThat(resultado.precoMedio()).isEqualByComparingTo("0.000001");
        assertThat(resultado.custoTotal()).isZero(); assertThat(resultado.valorAtual()).isEqualByComparingTo("10.00");
        assertThat(resultado.lucroPrejuizoPercentual()).isZero();
    }

    private void prepararCompra(Ativo alvo) {
        when(atual.bloquear()).thenReturn(usuario);
        when(ativos.findBySimboloIgnoreCase(alvo.getSimbolo())).thenReturn(Optional.of(alvo));
        when(corretoras.obterParaOperacao(10L, TipoTransacao.COMPRA)).thenReturn(corretora);
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
    }
    private Transacao transacao(Long id, Corretora c, TipoTransacao tipo, String quantidade, String valor, LocalDateTime instante) {
        return new Transacao(id, usuario, ativo, c, tipo, new BigDecimal(quantidade), new BigDecimal(valor), instante);
    }
}
