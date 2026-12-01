package com.curso.services;

import com.curso.cotacao.*;
import com.curso.domains.*;
import com.curso.domains.enums.FonteCotacao;
import com.curso.repositories.*;
import com.curso.services.exceptions.RegraNegocioException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.math.BigDecimal;
import java.util.Optional;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class CotacaoMoedaUnitTest {
    private final CotacaoOrchestrator fonte = mock(CotacaoOrchestrator.class);
    private final AtivoRepository ativos = mock(AtivoRepository.class);
    private final ConsultaRepository consultas = mock(ConsultaRepository.class);
    private final UsuarioAtualService atual = mock(UsuarioAtualService.class);
    private final CotacaoService service = new CotacaoService(fonte, ativos, consultas, atual);
    private final Usuario usuario = new Usuario(7L, "Ana", "ana@teste.invalid", "12345678901", "hash");

    @ParameterizedTest
    @ValueSource(strings = {"BRL", "USD"})
    void cotacaoDeAtivoNovoPreservaMoedaNoCadastroENoHistorico(String moeda) {
        String simbolo = moeda.equals("BRL") ? "PETR4" : "AAPL";
        String bolsa = moeda.equals("BRL") ? "B3" : "NASDAQ";
        when(atual.obter()).thenReturn(usuario);
        when(fonte.buscar(simbolo)).thenReturn(new CotacaoAtual(simbolo, "Empresa", bolsa, new BigDecimal("31.25"), FonteCotacao.BRAPI, moeda));
        var ativo = new Ativo(2L, simbolo, "Empresa", bolsa, moeda);
        if (moeda.equals("BRL")) when(ativos.obterOuCriar(simbolo, "Empresa", bolsa)).thenReturn(ativo);
        else when(ativos.obterOuCriar(simbolo, "Empresa", bolsa, moeda)).thenReturn(ativo);
        var resultado = service.buscar(simbolo);
        assertThat(resultado.moeda()).isEqualTo(moeda); assertThat(resultado.preco()).isEqualByComparingTo("31.25");
        verify(consultas).save(argThat(c -> c.getUsuario() == usuario && c.getAtivo() == ativo
                && c.getValor().compareTo(new BigDecimal("31.25")) == 0));
    }

    @Test
    void moedaDivergenteDeAtivoJaCadastradoNaoGravaConsulta() {
        when(atual.obter()).thenReturn(usuario);
        when(fonte.buscar("AAPL")).thenReturn(new CotacaoAtual("AAPL", "Empresa", "NASDAQ", BigDecimal.TEN, FonteCotacao.BRAPI, "USD"));
        when(ativos.findBySimboloIgnoreCase("AAPL")).thenReturn(Optional.of(new Ativo(2L, "AAPL", "Empresa", "NASDAQ", "BRL")));
        assertThatThrownBy(() -> service.buscar("AAPL")).isInstanceOf(RegraNegocioException.class);
        verifyNoInteractions(consultas);
    }
}
