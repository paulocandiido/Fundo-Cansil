package com.curso.cotacao;

import com.curso.domains.enums.FonteCotacao;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Stream;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class CotacaoFallbackUnitTest {
    @ParameterizedTest
    @MethodSource("cotacoesInvalidas")
    void respostaInvalidaDaPrimeiraFonteAcionaProximaEParaNoSucesso(CotacaoAtual invalida) {
        var primeira = mock(CotacaoProvider.class); var segunda = mock(CotacaoProvider.class); var terceira = mock(CotacaoProvider.class);
        when(primeira.fonte()).thenReturn(FonteCotacao.BRAPI); when(primeira.buscar("PETR4")).thenReturn(invalida);
        when(segunda.fonte()).thenReturn(FonteCotacao.ALPHA_VANTAGE);
        when(segunda.buscar("PETR4")).thenReturn(cotacao("PETR4", new BigDecimal("31.25"), FonteCotacao.ALPHA_VANTAGE));
        var resultado = new CotacaoOrchestrator(List.of(primeira, segunda, terceira)).buscar(" petr4 ");
        assertThat(resultado.simbolo()).isEqualTo("PETR4"); assertThat(resultado.preco()).isEqualByComparingTo("31.25");
        assertThat(resultado.fonte()).isEqualTo(FonteCotacao.ALPHA_VANTAGE); verifyNoInteractions(terceira);
    }

    static Stream<CotacaoAtual> cotacoesInvalidas() {
        return Stream.of(null, cotacao("PETR4", null, FonteCotacao.BRAPI),
                cotacao("PETR4", BigDecimal.ZERO, FonteCotacao.BRAPI),
                cotacao("PETR4", new BigDecimal("-1"), FonteCotacao.BRAPI),
                cotacao("VALE3", BigDecimal.TEN, FonteCotacao.BRAPI),
                cotacao("PETR4", BigDecimal.TEN, FonteCotacao.HG_FINANCE));
    }

    @Test
    void falhaInesperadaNaoVazaMensagemExternaNoErroAgregado() {
        var provider = mock(CotacaoProvider.class); when(provider.fonte()).thenReturn(FonteCotacao.BRAPI);
        when(provider.buscar("PETR4")).thenThrow(new IllegalStateException("segredo-externo"));
        var erro = catchThrowableOfType(() -> new CotacaoOrchestrator(List.of(provider)).buscar("PETR4"), CotacaoIndisponivelException.class);
        assertThat(erro).isNotNull(); assertThat(erro.getTentativas()).containsExactly("BRAPI: FALHA_INTERNA");
        assertThat(erro.getMessage()).doesNotContain("segredo-externo"); assertThat(erro.getCause()).isNull();
    }

    @Test
    void simboloInvalidoNaoConsultaProvedor() {
        var provider = mock(CotacaoProvider.class);
        assertThatThrownBy(() -> new CotacaoOrchestrator(List.of(provider)).buscar("PETR/4"))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(provider);
    }

    private static CotacaoAtual cotacao(String simbolo, BigDecimal valor, FonteCotacao fonte) {
        return new CotacaoAtual(simbolo, "Empresa", "B3", valor, fonte);
    }
}
