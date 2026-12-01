package com.curso.cotacao;

import com.curso.config.CotacaoProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.*;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class CatalogoEAutenticacaoUnitTest {
    private RestClient.Builder builder;
    private MockRestServiceServer server;
    private CotacaoProperties properties;
    @BeforeEach void preparar() {
        builder = RestClient.builder(); server = MockRestServiceServer.bindTo(builder).build();
        var fonte = new CotacaoProperties.Fonte("http://quotes.test", "segredo-falso");
        properties = new CotacaoProperties(fonte, fonte, fonte);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{}", "{\"stocks\":null}"})
    void catalogoAusenteNaoEhApresentadoComoListaValida(String corpo) {
        server.expect(anything()).andRespond(withSuccess(corpo, MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> new BrapiCatalogoClient(builder, properties).buscar()).isInstanceOf(RestClientException.class);
        server.verify();
    }

    @Test
    void acessoProibidoDoProvedorEhClassificadoSemVazarResposta() {
        server.expect(anything()).andRespond(withStatus(HttpStatus.FORBIDDEN).body("segredo-falso"));
        var erro = catchThrowableOfType(() -> new BrapiProvider(builder, properties).buscar("PETR4"), ProviderCotacaoException.class);
        assertThat(erro).isNotNull(); assertThat(erro.getCategoria()).isEqualTo("AUTENTICACAO");
        assertThat(erro.getMessage()).doesNotContain("segredo-falso"); assertThat(erro.getCause()).isNull(); server.verify();
    }
}
