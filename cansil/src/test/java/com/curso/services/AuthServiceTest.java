package com.curso.services;

import com.curso.domains.Usuario;
import com.curso.domains.dtos.AuthDTOs.*;
import com.curso.domains.enums.Papel;
import com.curso.repositories.UsuarioRepository;
import com.curso.security.JwtService;
import com.curso.services.exceptions.ConflitoException;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AuthServiceTest {
    @Test
    void cadastraComHashPapelUserSemExporCpf() {
        UsuarioRepository repo = mock(UsuarioRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(encoder.encode("segredo123")).thenReturn("hash");
        when(repo.saveAndFlush(any())).thenAnswer(invocation -> {
            Usuario usuario = invocation.getArgument(0);
            usuario.setId(1L);
            return usuario;
        });
        var service = new AuthService(repo, encoder, mock(JwtService.class), mock(AuthenticationManager.class));
        var resposta = service.cadastrar(new CadastroRequest("Ana", "ANA@TESTE.COM", "123.456.789-01", "segredo123"));

        assertEquals("ana@teste.com", resposta.email());
        assertEquals(Papel.USER, resposta.papel());
        verify(repo).saveAndFlush(argThat(usuario -> usuario.getSenhaHash().equals("hash")
                && usuario.getCpf().equals("12345678901")
                && usuario.getPapel() == Papel.USER
                && usuario.isAtivo()));
    }

    @Test
    void rejeitaCadastroDuplicado() {
        UsuarioRepository repo = mock(UsuarioRepository.class);
        when(repo.existsByEmailIgnoreCase(any())).thenReturn(true);
        var service = new AuthService(repo, mock(PasswordEncoder.class), mock(JwtService.class), mock(AuthenticationManager.class));
        assertThrows(ConflitoException.class,
                () -> service.cadastrar(new CadastroRequest("A", "a@x.com", "1", "12345678")));
    }

    @Test
    void loginNaoDistingueCredencialInvalida() {
        AuthenticationManager manager = mock(AuthenticationManager.class);
        when(manager.authenticate(any())).thenThrow(new BadCredentialsException("detalhe interno"));
        var service = new AuthService(mock(UsuarioRepository.class), mock(PasswordEncoder.class),
                mock(JwtService.class), manager);

        var erro = assertThrows(BadCredentialsException.class,
                () -> service.login(new LoginRequest("a@x.com", "senha-invalida")));
        assertEquals("Credenciais inválidas", erro.getMessage());
    }

    @Test
    void loginEmiteTokenSomenteDepoisDaAutenticacao() {
        AuthenticationManager manager = mock(AuthenticationManager.class);
        JwtService jwt = mock(JwtService.class);
        var autenticacao = UsernamePasswordAuthenticationToken.authenticated(
                "user@teste.com", null, java.util.List.of(() -> "ROLE_USER"));
        when(manager.authenticate(any())).thenReturn(autenticacao);
        when(jwt.emitir(autenticacao)).thenReturn("token-assinado");
        when(jwt.expiracaoEmSegundos()).thenReturn(3600L);
        var service = new AuthService(mock(UsuarioRepository.class), mock(PasswordEncoder.class), jwt, manager);

        TokenResponse resposta = service.login(new LoginRequest(" USER@TESTE.COM ", "segredo123"));

        assertEquals("token-assinado", resposta.token());
        assertEquals("Bearer", resposta.tipo());
        assertEquals(3600, resposta.expiraEmSegundos());
        verify(manager).authenticate(argThat(authentication ->
                authentication.getName().equals("user@teste.com")
                        && authentication.getCredentials().equals("segredo123")));
        verify(jwt).emitir(autenticacao);
    }
}
