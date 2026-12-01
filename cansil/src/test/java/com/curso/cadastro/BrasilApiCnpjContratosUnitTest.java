package com.curso.cadastro;

import com.curso.services.exceptions.CadastroIndisponivelException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.springframework.http.*;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import java.time.*;
import java.util.*;
import java.util.stream.Stream;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class BrasilApiCnpjContratosUnitTest {
    private MockRestServiceServer server;
    private BrasilApiCnpjClient client;
    private static final String CNPJ = "19131243000197";
    private static final Instant INSTANTE = Instant.parse("2026-11-17T12:00:00Z");

    @BeforeEach
    void preparar() {
        var builder = RestClient.builder(); server = MockRestServiceServer.bindTo(builder).build();
        client = new BrasilApiCnpjClient(builder, Clock.fixed(INSTANTE, ZoneOffset.UTC), "http://cadastro.test");
    }

    @ParameterizedTest
    @MethodSource("respostasInvalidas")
    void respostaIncompletaOuIdentidadeInvalidaNaoViraCadastro(String corpo) {
        server.expect(anything()).andRespond(withSuccess(corpo, MediaType.APPLICATION_JSON));
        var erro = catchThrowableOfType(() -> client.consultar(CNPJ), CadastroIndisponivelException.class);
        assertThat(erro).isNotNull(); assertThat(erro.getCause()).isNull();
        assertThat(erro.getMessage()).doesNotContain("confidencial"); server.verify();
    }

    static Stream<String> respostasInvalidas() throws Exception {
        ObjectMapper json = new ObjectMapper();
        List<String> respostas = new ArrayList<>(List.of("", "{}", "nao-e-json"));
        for (String nome : Arrays.asList(null, "", "   ", "confidencial\ncontrole", "a".repeat(255))) {
            var corpo = new LinkedHashMap<String, Object>(); corpo.put("cnpj", CNPJ);
            corpo.put("razao_social", nome); corpo.put("situacao_cadastral", 2);
            respostas.add(json.writeValueAsString(corpo));
        }
        respostas.add("{\"cnpj\":\"00000000000191\",\"razao_social\":\"Outra empresa\",\"situacao_cadastral\":2}");
        respostas.add("{\"cnpj\":\"123\",\"razao_social\":\"Empresa\",\"situacao_cadastral\":2}");
        respostas.add("{\"cnpj\":\"19131243000197\",\"razao_social\":\"Empresa\",\"situacao_cadastral\":null}");
        respostas.add("{\"cnpj\":\"19131243000197\",\"razao_social\":\"Empresa\",\"situacao_cadastral\":99}");
        return respostas.stream();
    }

    @ParameterizedTest
    @CsvSource({"1,NULA,false", "2,ATIVA,true", "3,SUSPENSA,false", "4,INAPTA,false", "8,BAIXADA,false"})
    void situacaoCadastralPreservaEstadoETimestampDaConsulta(int codigo, String situacao, boolean ativa) {
        server.expect(anything()).andRespond(withSuccess("{\"cnpj\":\"19131243000197\",\"razao_social\":\" Empresa \",\"situacao_cadastral\":" + codigo + "}", MediaType.APPLICATION_JSON));
        var resultado = client.consultar(CNPJ);
        assertThat(resultado.situacaoCadastral()).isEqualTo(situacao); assertThat(resultado.ativa()).isEqualTo(ativa);
        assertThat(resultado.razaoSocial()).isEqualTo("Empresa"); assertThat(resultado.consultadoEm()).isEqualTo(INSTANTE);
        server.verify();
    }

    @ParameterizedTest
    @ValueSource(ints = {401, 403, 429, 500, 503})
    void falhaHttpNaoReproduzConteudoExterno(int status) {
        server.expect(anything()).andRespond(withStatus(HttpStatusCode.valueOf(status)).body("confidencial"));
        assertThatThrownBy(() -> client.consultar(CNPJ)).isInstanceOf(CadastroIndisponivelException.class)
                .hasMessageNotContaining("confidencial"); server.verify();
    }
}
