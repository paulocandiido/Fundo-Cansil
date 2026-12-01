package com.curso.services;

import com.curso.domains.Usuario;
import com.curso.domains.enums.Papel;
import com.curso.repositories.UsuarioRepository;
import com.curso.services.exceptions.ObjectNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.springframework.security.authentication.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import java.time.Instant;
import java.util.Optional;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class UsuarioIdentidadeUnitTest {
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final UsuarioAtualService atual = new UsuarioAtualService(usuarios);
    private final Usuario usuario = new Usuario(7L, "Ana", "ana@teste.invalid", "12345678901", "hash");
    @AfterEach void limparContexto() { SecurityContextHolder.clearContext(); }

    @Test
    void ausenciaDeSessaoNaoConsultaIdentidade() {
        SecurityContextHolder.clearContext();
        assertThatThrownBy(atual::obter).isInstanceOf(BadCredentialsException.class);
        verifyNoInteractions(usuarios);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"nao-numerico", "9223372036854775808"})
    void identificadorDeTokenInvalidoNaoConsultaConta(String uid) {
        autenticarJwt(uid, "ana@teste.invalid");
        assertThatThrownBy(atual::obter).isInstanceOf(BadCredentialsException.class);
        verifyNoInteractions(usuarios);
    }

    @Test
    void idDoTokenComEmailDiferenteNaoAssumeConta() {
        autenticarJwt("7", "outra@teste.invalid"); when(usuarios.findById(7L)).thenReturn(Optional.of(usuario));
        assertThatThrownBy(atual::obter).isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void idEEmailDaMesmaContaPermitemVariacaoDeCaixa() {
        autenticarJwt("7", "ANA@TESTE.INVALID"); when(usuarios.findById(7L)).thenReturn(Optional.of(usuario));
        assertThat(atual.obter()).isSameAs(usuario);
    }

    @Test
    void contaRemovidaDepoisDoLoginNaoEhResolvidaPorOutroEmail() {
        autenticarJwt("7", "ana@teste.invalid");
        assertThatThrownBy(atual::obter).isInstanceOf(BadCredentialsException.class);
        verify(usuarios, never()).findByEmailIgnoreCase(any());
    }

    @Test
    void identidadeNaoJwtAusenteOuRemovidaAntesDoBloqueioRetornaErro() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("ana@teste.invalid", ""));
        assertThatThrownBy(atual::obter).isInstanceOf(ObjectNotFoundException.class);
        when(usuarios.findByEmailIgnoreCase("ana@teste.invalid")).thenReturn(Optional.of(usuario));
        assertThatThrownBy(atual::bloquear).isInstanceOf(ObjectNotFoundException.class);
    }

    @Test
    void emailAusenteNaAutenticacaoNaoRevelaSeOutraContaExiste() {
        assertThatThrownBy(() -> new UsuarioDetailsService(usuarios).loadUserByUsername(null))
                .isInstanceOf(UsernameNotFoundException.class).hasMessage("Credenciais inválidas");
        verify(usuarios).findByEmailIgnoreCase("");
    }

    @ParameterizedTest
    @CsvSource({"ADMIN,true", "USER,false"})
    void autenticacaoRecebePapelEEstadoDaContaPersistida(Papel papel, boolean ativa) {
        var conta = new Usuario(7L, "Ana", "ana@teste.invalid", "12345678901", "hash", papel, ativa);
        when(usuarios.findByEmailIgnoreCase("ana@teste.invalid")).thenReturn(Optional.of(conta));
        var detalhes = new UsuarioDetailsService(usuarios).loadUserByUsername(" ANA@TESTE.INVALID ");
        assertThat(detalhes.isEnabled()).isEqualTo(ativa);
        assertThat(detalhes.getAuthorities()).extracting(a -> a.getAuthority()).containsExactly("ROLE_" + papel);
        assertThat(detalhes.getUsername()).isEqualTo("ana@teste.invalid");
    }

    private void autenticarJwt(String uid, String email) {
        var builder = Jwt.withTokenValue("token-falso-apenas-unitario").header("alg", "HS256").subject(email)
                .issuedAt(Instant.parse("2026-11-17T12:00:00Z")).expiresAt(Instant.parse("2026-11-17T13:00:00Z"));
        if (uid != null) builder.claim("uid", uid);
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(builder.build()));
    }
}
