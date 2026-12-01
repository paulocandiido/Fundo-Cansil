package com.curso.cotacao;

import com.curso.config.CotacaoProperties;
import com.curso.domains.enums.FonteCotacao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class ContratosCotacaoUnitTest {
    RestClient.Builder builder;
    MockRestServiceServer server;
    CotacaoProperties properties;
    private static final String BUSCA_VALIDA = "{\"bestMatches\":[{\"1. symbol\":\"PETR4.SAO\",\"8. currency\":\"BRL\"}]}";

    @BeforeEach
    void preparar() {
        builder = RestClient.builder(); server = MockRestServiceServer.bindTo(builder).build();
        var fonte = new CotacaoProperties.Fonte("http://quotes.test", "segredo-falso");
        properties = new CotacaoProperties(fonte, fonte, fonte);
    }

    @ParameterizedTest
    @MethodSource("errosAlpha")
    void alphaClassificaErroDeNegocioSemExporTextoExterno(String corpo, String categoria) {
        responder(corpo);
        conferirFalha(new AlphaVantageProvider(builder, properties), categoria);
    }

    static Stream<Arguments> errosAlpha() {
        return Stream.of(
                Arguments.of("{\"Information\":\"invalid api key segredo-falso\"}", "AUTENTICACAO"),
                Arguments.of("{\"Note\":\"limit exceeded segredo-falso\"}", "LIMITE"),
                Arguments.of("{\"Note\":\"frequency exceeded segredo-falso\"}", "LIMITE"),
                Arguments.of("{\"Information\":\"premium segredo-falso\"}", "PLANO"),
                Arguments.of("{\"Information\":\"subscription segredo-falso\"}", "PLANO"),
                Arguments.of("{\"Error Message\":\"invalid request segredo-falso\"}", "ERRO_DO_PROVEDOR"),
                Arguments.of("{\"Error Message\":\"key rejected segredo-falso\"}", "ERRO_DO_PROVEDOR"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{}", "{\"bestMatches\":[]}", "{\"bestMatches\":[null,{},{\"1. symbol\":\"VALE3.SAO\",\"8. currency\":\"BRL\"},{\"1. symbol\":\"PETR4.SAO\",\"8. currency\":\"USD\"}]}"})
    void alphaRecusaBuscaSemAtivoExatoEmReal(String corpo) {
        responder(corpo);
        conferirFalha(new AlphaVantageProvider(builder, properties), "BUSCA_SEM_ATIVO");
    }

    @ParameterizedTest
    @MethodSource("precosAlphaInvalidos")
    void alphaRecusaPrecoAusenteOuInvalido(String corpo, String categoria) {
        responder(BUSCA_VALIDA); responder(corpo);
        conferirFalha(new AlphaVantageProvider(builder, properties), categoria);
    }

    static Stream<Arguments> precosAlphaInvalidos() {
        return Stream.of(
                Arguments.of("", "COTACAO_AUSENTE"), Arguments.of("{}", "COTACAO_AUSENTE"),
                Arguments.of("{\"Global Quote\":{}}", "COTACAO_AUSENTE"),
                Arguments.of("{\"Global Quote\":{\"05. price\":\" \"}}", "COTACAO_AUSENTE"),
                Arguments.of("{\"Global Quote\":{\"05. price\":\"0\"}}", "COTACAO_AUSENTE"),
                Arguments.of("{\"Global Quote\":{\"05. price\":\"-1\"}}", "COTACAO_AUSENTE"),
                Arguments.of("{\"Global Quote\":{\"05. price\":\"segredo-falso\"}}", "RESPOSTA_INVALIDA"));
    }

    @Test
    void alphaAceitaPrecoPositivoEUsaTickerQuandoNomeEstaAusente() {
        responder(BUSCA_VALIDA); responder("{\"Global Quote\":{\"05. price\":\"0.01\"}}");
        var cotacao = new AlphaVantageProvider(builder, properties).buscar("PETR4");
        assertThat(cotacao.nome()).isEqualTo("PETR4");
        assertThat(cotacao.preco()).isEqualByComparingTo("0.01");
        assertThat(cotacao.moeda()).isEqualTo("BRL"); server.verify();
    }

    @ParameterizedTest
    @MethodSource("errosHg")
    void hgClassificaMensagensSemExporCredencial(String corpo, String categoria) {
        responder(corpo); conferirFalha(new HgFinanceProvider(builder, properties), categoria);
    }

    static Stream<Arguments> errosHg() {
        return Stream.of(
                Arguments.of("{\"results\":{\"error\":true,\"message\":\"plan segredo-falso\"}}", "PLANO"),
                Arguments.of("{\"results\":{\"error\":true,\"message\":\"premium segredo-falso\"}}", "PLANO"),
                Arguments.of("{\"results\":{\"error\":true,\"message\":\"limit segredo-falso\"}}", "LIMITE"),
                Arguments.of("{\"results\":{\"error\":true,\"message\":\"quota segredo-falso\"}}", "LIMITE"),
                Arguments.of("{\"results\":{\"error\":true}}", "ERRO_DO_PROVEDOR"),
                Arguments.of("", "COTACAO_AUSENTE"), Arguments.of("{}", "COTACAO_AUSENTE"),
                Arguments.of("{\"results\":{}}", "COTACAO_AUSENTE"),
                Arguments.of("{\"results\":{\"VALE3\":{\"symbol\":\"VALE3\",\"price\":10}}}", "COTACAO_AUSENTE"),
                Arguments.of("{\"results\":{\"PETR4\":{\"symbol\":\"PETR4\"}}}", "COTACAO_AUSENTE"),
                Arguments.of("{\"results\":{\"PETR4\":{\"symbol\":\"PETR4\",\"price\":0}}}", "COTACAO_AUSENTE"));
    }

    @Test
    void hgIgnoraItemNuloEPreservaCotacaoComNomeOpcional() {
        responder("{\"valid_key\":true,\"results\":{\"OUTRO\":null,\"PETR4\":{\"symbol\":\"PETR4\",\"price\":10.50}}}");
        var cotacao = new HgFinanceProvider(builder, properties).buscar("PETR4");
        assertThat(cotacao.nome()).isEqualTo("PETR4");
        assertThat(cotacao.fonte()).isEqualTo(FonteCotacao.HG_FINANCE);
        assertThat(cotacao.preco()).isEqualByComparingTo("10.50"); server.verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{}", "{\"results\":[null]}", "{\"results\":[{}]}",
            "{\"results\":[{\"symbol\":\"PETR4\",\"data\":{}}]}",
            "{\"results\":[{\"symbol\":\"PETR4\",\"data\":{\"regularMarketPrice\":0}}]}"})
    void brapiRecusaRespostaSemCotacaoUtilizavel(String corpo) {
        responder(corpo); conferirFalha(new BrapiProvider(builder, properties), "DADO_AUSENTE_OU_INVALIDO");
    }

    @Test
    void brapiPreservaMoedaEIdentidadeDoDadoComNomeOpcional() {
        responder("{\"results\":[{\"data\":{\"symbol\":\"PETR4\",\"currency\":\"USD\",\"regularMarketPrice\":10}}]}");
        var cotacao = new BrapiProvider(builder, properties).buscar("PETR4");
        assertThat(cotacao.nome()).isEqualTo("PETR4"); assertThat(cotacao.simbolo()).isEqualTo("PETR4");
        assertThat(cotacao.moeda()).isEqualTo("USD"); assertThat(cotacao.preco()).isEqualByComparingTo("10"); server.verify();
    }

    private void responder(String corpo) {
        server.expect(anything()).andRespond(withSuccess(corpo, MediaType.APPLICATION_JSON));
    }

    private void conferirFalha(CotacaoProvider provider, String categoria) {
        var erro = catchThrowableOfType(() -> provider.buscar("PETR4"), ProviderCotacaoException.class);
        assertThat(erro).isNotNull(); assertThat(erro.getCategoria()).isEqualTo(categoria);
        assertThat(erro.getMessage()).doesNotContain("segredo-falso"); assertThat(erro.getCause()).isNull();
        server.verify();
    }
}
