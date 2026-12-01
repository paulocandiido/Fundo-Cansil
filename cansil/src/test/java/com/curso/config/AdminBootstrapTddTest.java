package com.curso.config;

import com.curso.repositories.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.Arguments;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import java.util.stream.Stream;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class AdminBootstrapTddTest {
    private static final ValidatorFactory VALIDACAO = Validation.buildDefaultValidatorFactory();
    @AfterAll static void fecharValidacao() { VALIDACAO.close(); }
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @Test
    void senhaComSeteCaracteresNaoCriaAdministradorForaDaPolitica() {
        inicializador("admin@teste.invalid", "1234567").criarAdministradorInicial();
        verifyNoInteractions(usuarios);
    }

    @Test
    void senhaAcimaDeSetentaEDoisBytesNaoInterrompeAInicializacao() {
        assertThatCode(() -> inicializador("admin@teste.invalid", "é".repeat(37)).criarAdministradorInicial())
                .doesNotThrowAnyException();
        verifyNoInteractions(usuarios);
    }

    @Test
    void emailInvalidoNaoCriaAdministradorQueNaoConseguiriaFazerLogin() {
        inicializador("email-sem-arroba", "senha-teste-123").criarAdministradorInicial();
        verifyNoInteractions(usuarios);
    }

    @ParameterizedTest
    @MethodSource("dadosInvalidos")
    void dadosInvalidosDoAmbienteNaoCriamContaNemDerrubamApi(String nome, String email, String cpf, String senha) {
        assertThatCode(() -> new AdminInitializer(usuarios, encoder, VALIDACAO.getValidator(), nome, email, cpf, senha)
                .criarAdministradorInicial()).doesNotThrowAnyException();
        verifyNoInteractions(usuarios);
    }

    static Stream<Arguments> dadosInvalidos() {
        return Stream.of(
                Arguments.of("Admin", "admin@teste.invalid", "12345678901", null),
                Arguments.of("Admin", "admin@teste.invalid", "12345678901", "   "),
                Arguments.of("Admin", "admin@teste.invalid", "12345678901", "a".repeat(73)),
                Arguments.of(null, "admin@teste.invalid", "12345678901", "12345678"),
                Arguments.of("   ", "admin@teste.invalid", "12345678901", "12345678"),
                Arguments.of("a".repeat(121), "admin@teste.invalid", "12345678901", "12345678"),
                Arguments.of("Admin", null, "12345678901", "12345678"),
                Arguments.of("Admin", "   ", "12345678901", "12345678"),
                Arguments.of("Admin", "a".repeat(150) + "@teste.invalid", "12345678901", "12345678"),
                Arguments.of("Admin", "admin@teste.invalid", null, "12345678"),
                Arguments.of("Admin", "admin@teste.invalid", "123", "12345678"));
    }

    @ParameterizedTest
    @MethodSource("senhasValidas")
    void senhasNosLimitesGeramContaAtivaComHashVerificavel(String senha) {
        inicializador("admin@teste.invalid", senha).criarAdministradorInicial();
        var captor = org.mockito.ArgumentCaptor.forClass(com.curso.domains.Usuario.class);
        verify(usuarios).saveAndFlush(captor.capture());
        var usuario = captor.getValue();
        assertThat(usuario.isAtivo()).isTrue();
        assertThat(usuario.getPapel()).isEqualTo(com.curso.domains.enums.Papel.ADMIN);
        assertThat(encoder.matches(senha, usuario.getSenhaHash())).isTrue();
    }
    static Stream<String> senhasValidas() { return Stream.of("12345678", "a".repeat(72), "é".repeat(36)); }

    private AdminInitializer inicializador(String email, String senha) {
        return new AdminInitializer(usuarios, encoder, VALIDACAO.getValidator(), "Administrador", email, "12345678901", senha);
    }
}
