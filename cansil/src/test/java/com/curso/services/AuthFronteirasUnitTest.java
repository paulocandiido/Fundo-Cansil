package com.curso.services;

import com.curso.domains.dtos.AuthDTOs.*;
import com.curso.repositories.UsuarioRepository;
import com.curso.security.JwtService;
import com.curso.services.exceptions.ConflitoException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.util.stream.Stream;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthFronteirasUnitTest {
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final JwtService jwt = mock(JwtService.class);
    private final AuthenticationManager autenticacao = mock(AuthenticationManager.class);
    private final AuthService service = new AuthService(usuarios, encoder, jwt, autenticacao);

    @ParameterizedTest
    @MethodSource("loginsInvalidos")
    void loginInvalidoNaoChegaAoAutenticadorNemEmiteToken(LoginRequest entrada) {
        assertThatThrownBy(() -> service.login(entrada)).isInstanceOf(BadCredentialsException.class)
                .hasMessage("Credenciais inválidas");
        verifyNoInteractions(usuarios, encoder, jwt, autenticacao);
    }
    static Stream<LoginRequest> loginsInvalidos() {
        return Stream.of(null, new LoginRequest(null, "senha-123"), new LoginRequest("a@teste.invalid", null),
                new LoginRequest("a@teste.invalid", " "), new LoginRequest("a@teste.invalid", "a".repeat(73)),
                new LoginRequest("a@teste.invalid", "é".repeat(37)));
    }

    @ParameterizedTest
    @MethodSource("cadastrosInvalidos")
    void senhaInvalidaNoCadastroNaoConsultaBancoNemGeraHash(CadastroRequest entrada) {
        assertThatThrownBy(() -> service.cadastrar(entrada)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(usuarios, encoder, jwt, autenticacao);
    }
    static Stream<CadastroRequest> cadastrosInvalidos() {
        return Stream.of(null, cadastro(null), cadastro(""), cadastro("1234567"), cadastro("a".repeat(73)), cadastro("é".repeat(37)));
    }

    @Test
    void cpfDuplicadoNoCadastroPublicoRecusaAntesDeGravar() {
        when(usuarios.existsByCpf("12345678901")).thenReturn(true);
        assertThatThrownBy(() -> service.cadastrar(cadastro("senha-123"))).isInstanceOf(ConflitoException.class);
        verifyNoInteractions(encoder, jwt, autenticacao);
        verify(usuarios, never()).saveAndFlush(any());
    }
    private static CadastroRequest cadastro(String senha) {
        return new CadastroRequest("Ana", "ana@teste.invalid", "12345678901", senha);
    }
}
