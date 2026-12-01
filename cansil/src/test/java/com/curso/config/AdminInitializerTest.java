package com.curso.config;

import com.curso.domains.Usuario;
import com.curso.domains.enums.Papel;
import com.curso.repositories.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterAll;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AdminInitializerTest {
    private static final ValidatorFactory VALIDACAO = Validation.buildDefaultValidatorFactory();
    @AfterAll static void fecharValidacao() { VALIDACAO.close(); }
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final PasswordEncoder encoder = new BCryptPasswordEncoder();

    @Test
    void cpfDuplicadoNaoImpedeInicializacaoDaAplicacaoNemAlteraContaExistente() {
        when(usuarios.existsByCpf("12345678901")).thenReturn(true);

        new ApplicationContextRunner()
                .withInitializer(context -> context.getEnvironment().setActiveProfiles("dev"))
                .withUserConfiguration(AdminInitializer.class)
                .withBean(UsuarioRepository.class, () -> usuarios)
                .withBean(PasswordEncoder.class, () -> encoder)
                .withBean(Validator.class, VALIDACAO::getValidator)
                .withPropertyValues("app.bootstrap.admin.cpf=123.456.789-01",
                        "app.bootstrap.admin.password=senha-de-teste")
                .run(context -> assertThat(context).hasNotFailed().hasSingleBean(AdminInitializer.class));

        verify(usuarios, never()).save(any());
        verify(usuarios, never()).saveAndFlush(any());
    }

    @Test
    void administradorNovoRecebeHashBcryptPapelAdminEEstadoAtivo() {
        inicializador("123.456.789-01", "senha-de-teste").criarAdministradorInicial();

        verify(usuarios).saveAndFlush(argThat(usuario ->
                usuario.getEmail().equals("admin@teste.invalid")
                        && usuario.getCpf().equals("12345678901")
                        && usuario.getPapel() == Papel.ADMIN
                        && usuario.isAtivo()
                        && !usuario.getSenhaHash().equals("senha-de-teste")
                        && encoder.matches("senha-de-teste", usuario.getSenhaHash())));
    }

    @Test
    void emailExistenteNaoPromoveNemTrocaSenhaDaConta() {
        Usuario existente = new Usuario(1L, "Usuário", "admin@teste.invalid", "12345678901", "hash-atual");
        when(usuarios.findByEmailIgnoreCase("admin@teste.invalid")).thenReturn(Optional.of(existente));

        inicializador("12345678901", "senha-de-teste").criarAdministradorInicial();

        assertThat(existente.getPapel()).isEqualTo(Papel.USER);
        assertThat(existente.getSenhaHash()).isEqualTo("hash-atual");
        verify(usuarios, never()).saveAndFlush(any());
    }

    @Test
    void semSenhaNaoConsultaNemAlteraBanco() {
        inicializador("12345678901", "").criarAdministradorInicial();
        verifyNoInteractions(usuarios);
    }

    @Test
    void cpfVazioNaoCriaContaInvalidaNemInterrompeAplicacao() {
        assertDoesNotThrow(() -> inicializador("", "senha-de-teste").criarAdministradorInicial());
        verify(usuarios, never()).saveAndFlush(any());
    }

    @Test
    void conflitoConcorrenteNoCadastroNaoInterrompeAplicacao() {
        when(usuarios.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("conflito"));
        assertDoesNotThrow(() -> inicializador("12345678901", "senha-de-teste").criarAdministradorInicial());
    }

    private AdminInitializer inicializador(String cpf, String senha) {
        return new AdminInitializer(usuarios, encoder, VALIDACAO.getValidator(), " Admin ", " ADMIN@TESTE.INVALID ", cpf, senha);
    }
}
