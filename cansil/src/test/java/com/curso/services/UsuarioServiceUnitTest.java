package com.curso.services;

import com.curso.domains.Usuario;
import com.curso.domains.dtos.UsuarioDTOs.*;
import com.curso.domains.enums.Papel;
import com.curso.repositories.UsuarioRepository;
import com.curso.services.exceptions.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceUnitTest {
    @Mock UsuarioRepository usuarios;
    @Mock PasswordEncoder encoder;
    UsuarioService service;

    @BeforeEach
    void preparar() { service = new UsuarioService(usuarios, encoder); }

    @ParameterizedTest
    @EnumSource(Papel.class)
    void cadastroDisponivelNormalizaIdentidadeEPreservaPapelSolicitado(Papel papel) {
        when(encoder.encode("senha-teste-123")).thenReturn("hash-protegido");
        when(usuarios.saveAndFlush(any())).thenAnswer(invocacao -> {
            Usuario salvo = invocacao.getArgument(0); salvo.setId(17L); return salvo;
        });

        var resultado = service.cadastrar(new UsuarioCreateRequest(" Ana ", " ANA@TESTE.INVALID ",
                "123.456.789-01", "senha-teste-123", papel));

        assertThat(resultado).isEqualTo(new UsuarioResponse(17L, "Ana", "ana@teste.invalid", papel, true));
        var captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getCpf()).isEqualTo("12345678901");
        assertThat(captor.getValue().getSenhaHash()).isEqualTo("hash-protegido").isNotEqualTo("senha-teste-123");
    }

    @Test
    void cadastroRecusaEmailDuplicadoSemGerarHashOuGravar() {
        when(usuarios.findByEmailIgnoreCase("ana@teste.invalid")).thenReturn(Optional.of(usuario(Papel.USER, true)));
        assertThatThrownBy(() -> service.cadastrar(cadastro("senha-teste-123"))).isInstanceOf(ConflitoException.class);
        verifyNoInteractions(encoder); verify(usuarios, never()).saveAndFlush(any());
    }

    @Test
    void cadastroRecusaCpfDuplicadoSemGravar() {
        when(usuarios.existsByCpf("12345678901")).thenReturn(true);
        assertThatThrownBy(() -> service.cadastrar(cadastro("senha-teste-123"))).isInstanceOf(ConflitoException.class);
        verifyNoInteractions(encoder); verify(usuarios, never()).saveAndFlush(any());
    }

    @Test
    void conflitoEntreCadastrosSimultaneosRetornaConflitoSemDetalheDoBanco() {
        when(encoder.encode(any())).thenReturn("hash");
        when(usuarios.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("SQL com dados privados"));
        assertThatThrownBy(() -> service.cadastrar(cadastro("senha-teste-123")))
                .isInstanceOf(ConflitoException.class).hasMessage("E-mail ou CPF já cadastrado");
    }

    @Test
    void edicaoPodeManterOProprioEmailEPreservaCpfESenha() {
        Usuario atual = usuario(Papel.USER, true);
        prepararEdicao(atual);
        when(usuarios.findByEmailIgnoreCase("ana@teste.invalid")).thenReturn(Optional.of(atual));
        when(usuarios.saveAndFlush(any())).thenAnswer(invocacao -> invocacao.getArgument(0));

        var resposta = service.atualizar(17L, new UsuarioUpdateRequest(" Ana Atualizada ", " ANA@TESTE.INVALID ", Papel.USER, true));

        assertThat(resposta.nome()).isEqualTo("Ana Atualizada");
        assertThat(resposta.email()).isEqualTo("ana@teste.invalid");
        assertThat(atual.getCpf()).isEqualTo("12345678901");
        assertThat(atual.getSenhaHash()).isEqualTo("hash-anterior");
        verifyNoInteractions(encoder);
    }

    @Test
    void edicaoNaoPodeUsarEmailDeOutraContaENaoMudaDadosAntesDaValidacao() {
        Usuario atual = usuario(Papel.USER, true);
        prepararEdicao(atual);
        Usuario outro = new Usuario(18L, "Outra", "outra@teste.invalid", "11122233344", "outro-hash");
        when(usuarios.findByEmailIgnoreCase("outra@teste.invalid")).thenReturn(Optional.of(outro));
        assertThatThrownBy(() -> service.atualizar(17L, new UsuarioUpdateRequest("Mudanca", outro.getEmail(), Papel.ADMIN, false)))
                .isInstanceOf(ConflitoException.class);
        assertThat(atual.getNome()).isEqualTo("Ana");
        assertThat(atual.getPapel()).isEqualTo(Papel.USER);
        assertThat(atual.isAtivo()).isTrue();
        verify(usuarios, never()).saveAndFlush(any());
    }

    @Test
    void bloqueioAdministrativoAusenteImpedeGravacao() {
        when(usuarios.bloquearAdministracao()).thenReturn(null);
        assertThatThrownBy(() -> service.atualizar(17L, new UsuarioUpdateRequest("Ana", "ana@teste.invalid", Papel.USER, true)))
                .isInstanceOf(IllegalStateException.class);
        verify(usuarios, never()).saveAndFlush(any());
    }

    @Test
    void consultaDeIdInexistenteRetornaErroDeDominio() {
        assertThatThrownBy(() -> service.buscar(404L)).isInstanceOf(ObjectNotFoundException.class)
                .hasMessage("Usuário não encontrado");
    }

    @Test
    void edicaoDeIdInexistenteRetornaErroSemGravar() {
        when(usuarios.bloquearAdministracao()).thenReturn(1);
        assertThatThrownBy(() -> service.atualizar(404L, new UsuarioUpdateRequest("Ana", "ana@teste.invalid", Papel.USER, true)))
                .isInstanceOf(ObjectNotFoundException.class);
        verify(usuarios, never()).saveAndFlush(any());
    }

    @Test
    void listagemRetornaSomenteOsDadosAdministrativosPrevistos() {
        when(usuarios.findAll(any(Sort.class))).thenReturn(List.of(usuario(Papel.ADMIN, true)));
        assertThat(service.listar()).containsExactly(new UsuarioResponse(17L, "Ana", "ana@teste.invalid", Papel.ADMIN, true));
    }

    @Test
    void trocaDeSenhaProduzHashBcryptVerificavelSemAlterarIdentidade() {
        Usuario atual = usuario(Papel.ADMIN, true);
        when(usuarios.bloquear(17L)).thenReturn(Optional.of(atual));
        var bcrypt = new BCryptPasswordEncoder();
        new UsuarioService(usuarios, bcrypt).alterarSenha(17L, new AlterarSenhaRequest("nova-senha-123"));
        assertThat(atual.getSenhaHash()).isNotEqualTo("nova-senha-123").isNotEqualTo("hash-anterior");
        assertThat(bcrypt.matches("nova-senha-123", atual.getSenhaHash())).isTrue();
        assertThat(atual.getEmail()).isEqualTo("ana@teste.invalid");
        assertThat(atual.getPapel()).isEqualTo(Papel.ADMIN);
        verify(usuarios).saveAndFlush(atual);
    }

    @ParameterizedTest
    @MethodSource("senhasInvalidas")
    void senhaInvalidaNaoConsultaBancoNemCriaHash(String senha) {
        assertThatThrownBy(() -> service.cadastrar(cadastro(senha))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.alterarSenha(17L, new AlterarSenhaRequest(senha))).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(usuarios, encoder);
    }

    @ParameterizedTest
    @MethodSource("senhasNoLimite")
    void senhaNoLimiteDeCaracteresEBytesPodeSerCadastrada(String senha) {
        when(encoder.encode(senha)).thenReturn("hash");
        when(usuarios.saveAndFlush(any())).thenAnswer(invocacao -> invocacao.getArgument(0));
        assertThatCode(() -> service.cadastrar(cadastro(senha))).doesNotThrowAnyException();
        verify(usuarios).saveAndFlush(argThat(u -> u.getSenhaHash().equals("hash")));
    }

    static Stream<String> senhasInvalidas() { return Stream.of(null, "", "        ", "1234567", "a".repeat(73), "é".repeat(37)); }
    static Stream<String> senhasNoLimite() { return Stream.of("12345678", "a".repeat(72), "é".repeat(36)); }
    private UsuarioCreateRequest cadastro(String senha) {
        return new UsuarioCreateRequest("Ana", "ana@teste.invalid", "12345678901", senha, Papel.USER);
    }
    private Usuario usuario(Papel papel, boolean ativo) {
        return new Usuario(17L, "Ana", "ana@teste.invalid", "12345678901", "hash-anterior", papel, ativo);
    }
    private void prepararEdicao(Usuario usuario) {
        when(usuarios.bloquearAdministracao()).thenReturn(1);
        when(usuarios.bloquear(usuario.getId())).thenReturn(Optional.of(usuario));
    }
}
