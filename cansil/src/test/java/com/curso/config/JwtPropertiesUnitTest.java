package com.curso.config;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import java.time.Duration;
import java.util.stream.Stream;
import static org.assertj.core.api.Assertions.*;

class JwtPropertiesUnitTest {
    @ParameterizedTest
    @MethodSource("configuracoesInvalidas")
    void configuracaoInvalidaIdentificaCampoSemRevelarSegredo(String segredo, Duration expiracao, String emissor, String campo) {
        assertThatThrownBy(() -> new JwtProperties(segredo, expiracao, emissor))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining(campo)
                .hasMessageNotContaining("segredo-falso");
    }

    static Stream<Arguments> configuracoesInvalidas() {
        String chave = "segredo-falso-de-testes-com-32-bytes";
        return Stream.of(
                Arguments.of(null, Duration.ofMinutes(1), "cansil", "secret"),
                Arguments.of("a".repeat(31), Duration.ofMinutes(1), "cansil", "secret"),
                Arguments.of(chave, null, "cansil", "expiration"),
                Arguments.of(chave, Duration.ZERO, "cansil", "expiration"),
                Arguments.of(chave, Duration.ofSeconds(-1), "cansil", "expiration"),
                Arguments.of(chave, Duration.ofMinutes(1), null, "issuer"),
                Arguments.of(chave, Duration.ofMinutes(1), "  ", "issuer"));
    }

    @ParameterizedTest
    @MethodSource("chavesNoLimite")
    void chaveComTrintaEDoisBytesEExpiracaoPositivaSaoAceitas(String chave) {
        var configuracao = new JwtProperties(chave, Duration.ofSeconds(1), "cansil-teste");
        assertThat(configuracao.expiration()).isEqualTo(Duration.ofSeconds(1));
        assertThat(configuracao.issuer()).isEqualTo("cansil-teste");
    }
    static Stream<String> chavesNoLimite() { return Stream.of("a".repeat(32), "é".repeat(16)); }
}
