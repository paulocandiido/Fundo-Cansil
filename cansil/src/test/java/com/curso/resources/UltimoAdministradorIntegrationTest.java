package com.curso.resources;

import com.curso.cansil.CansilApplication;
import com.curso.domains.Usuario;
import com.curso.domains.dtos.UsuarioDTOs.UsuarioUpdateRequest;
import com.curso.domains.enums.Papel;
import com.curso.repositories.UsuarioRepository;
import com.curso.services.UsuarioService;
import com.curso.services.exceptions.UltimoAdministradorException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = CansilApplication.class, properties = {
        "spring.datasource.url=jdbc:h2:mem:ultimo-administrador;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=15000"
})
@AutoConfigureMockMvc
class UltimoAdministradorIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UsuarioRepository usuarios;
    @Autowired UsuarioService service;
    @Autowired PasswordEncoder encoder;

    @BeforeEach
    void limparBancoIsolado() { usuarios.deleteAll(); }

    @ParameterizedTest
    @CsvSource({"USER,true", "ADMIN,false", "USER,false"})
    void ultimoAdministradorNaoPodePerderPapelOuSerDesativado(Papel papel, boolean ativo) throws Exception {
        Usuario admin = usuario(1, Papel.ADMIN, true);
        alterar(admin, papel, ativo).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ULTIMO_ADMINISTRADOR"))
                .andExpect(jsonPath("$.message").value(new UltimoAdministradorException().getMessage()));
        Usuario preservado = usuarios.findById(admin.getId()).orElseThrow();
        assertEquals(Papel.ADMIN, preservado.getPapel());
        assertTrue(preservado.isAtivo());
        assertEquals(admin.getNome(), preservado.getNome());
        assertEquals(admin.getSenhaHash(), preservado.getSenhaHash());
        assertEquals(1, usuarios.countByPapelAndAtivoTrue(Papel.ADMIN));
    }

    @Test
    void administradorInativoNaoContaComoSubstituto() throws Exception {
        Usuario admin = usuario(1, Papel.ADMIN, true);
        usuario(2, Papel.ADMIN, false);
        alterar(admin, Papel.USER, true).andExpect(status().isConflict());
        alterar(admin, Papel.ADMIN, false).andExpect(status().isConflict());
        assertEquals(1, usuarios.countByPapelAndAtivoTrue(Papel.ADMIN));
    }

    @ParameterizedTest
    @CsvSource({"USER,true", "ADMIN,false", "USER,false"})
    void outroAdministradorAtivoPermiteAAlteracao(Papel papel, boolean ativo) throws Exception {
        Usuario primeiro = usuario(1, Papel.ADMIN, true);
        Usuario segundo = usuario(2, Papel.ADMIN, true);
        alterar(primeiro, papel, ativo).andExpect(status().isOk())
                .andExpect(jsonPath("$.papel").value(papel.name()))
                .andExpect(jsonPath("$.ativo").value(ativo));
        assertEquals(1, usuarios.countByPapelAndAtivoTrue(Papel.ADMIN));
        alterar(segundo, Papel.USER, false).andExpect(status().isConflict());
    }

    @Test
    void ativarOutroAdministradorLiberaATransferenciaDeAcesso() throws Exception {
        Usuario primeiro = usuario(1, Papel.ADMIN, true);
        Usuario segundo = usuario(2, Papel.ADMIN, false);
        alterar(segundo, Papel.ADMIN, true).andExpect(status().isOk());
        alterar(primeiro, Papel.USER, true).andExpect(status().isOk());
        assertEquals(1, usuarios.countByPapelAndAtivoTrue(Papel.ADMIN));
        assertTrue(usuarios.existsByIdAndPapelAndAtivoTrue(segundo.getId(), Papel.ADMIN));
    }

    @Test
    void usuarioComumOuAdministradorInativoPodeSerDesativadoOuRebaixado() throws Exception {
        usuario(1, Papel.ADMIN, true);
        Usuario comum = usuario(2, Papel.USER, true);
        Usuario inativo = usuario(3, Papel.ADMIN, false);
        alterar(comum, Papel.USER, false).andExpect(status().isOk());
        alterar(inativo, Papel.USER, false).andExpect(status().isOk());
        assertEquals(1, usuarios.countByPapelAndAtivoTrue(Papel.ADMIN));
    }

    @Test
    void ultimoAdministradorPodeEditarCadastroESenha() throws Exception {
        Usuario admin = usuario(1, Papel.ADMIN, true);
        mvc.perform(put("/api/usuarios/" + admin.getId()).with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new UsuarioUpdateRequest("Nome atualizado",
                                "novo-admin@teste.invalid", Papel.ADMIN, true))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nome").value("Nome atualizado"));
        mvc.perform(put("/api/usuarios/" + admin.getId() + "/senha").with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"senha\":\"nova-senha-123\"}"))
                .andExpect(status().isNoContent());
        Usuario atualizado = usuarios.findById(admin.getId()).orElseThrow();
        assertTrue(encoder.matches("nova-senha-123", atualizado.getSenhaHash()));
        assertEquals(admin.getCpf(), atualizado.getCpf());
        assertEquals("novo-admin@teste.invalid", atualizado.getEmail());
        assertEquals(1, usuarios.countByPapelAndAtivoTrue(Papel.ADMIN));
    }

    @Test
    void requisicaoDiretaComJwtRealTambemPreservaUltimoAdministrador() throws Exception {
        Usuario admin = usuario(1, Papel.ADMIN, true);
        var login = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", admin.getEmail(), "senha", "senha-teste-123"))))
                .andExpect(status().isOk()).andReturn();
        String token = json.readTree(login.getResponse().getContentAsString()).get("token").asText();
        mvc.perform(put("/api/usuarios/" + admin.getId()).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(dados(admin, Papel.USER, true))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ULTIMO_ADMINISTRADOR"));
        mvc.perform(delete("/api/usuarios/" + admin.getId()).header("Authorization", "Bearer " + token))
                .andExpect(status().isMethodNotAllowed());
        assertEquals(1, usuarios.countByPapelAndAtivoTrue(Papel.ADMIN));
    }

    @Test
    void alteracoesSimultaneasDeDoisAdministradoresPreservamUmAtivo() throws Exception {
        Usuario primeiro = usuario(1, Papel.ADMIN, true);
        Usuario segundo = usuario(2, Papel.ADMIN, true);
        var pool = Executors.newFixedThreadPool(2);
        var prontos = new CountDownLatch(2);
        var inicio = new CountDownLatch(1);
        try {
            var a = pool.submit(alteracaoConcorrente(primeiro, Papel.USER, true, prontos, inicio));
            var b = pool.submit(alteracaoConcorrente(segundo, Papel.ADMIN, false, prontos, inicio));
            assertTrue(prontos.await(10, TimeUnit.SECONDS));
            inicio.countDown();
            int sucessos = (a.get(25, TimeUnit.SECONDS) ? 1 : 0) + (b.get(25, TimeUnit.SECONDS) ? 1 : 0);
            assertEquals(1, sucessos);
            assertEquals(1, usuarios.countByPapelAndAtivoTrue(Papel.ADMIN));
        } finally {
            inicio.countDown();
            pool.shutdownNow();
            assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));
        }
    }

    private Callable<Boolean> alteracaoConcorrente(Usuario usuario, Papel papel, boolean ativo,
                                                   CountDownLatch prontos, CountDownLatch inicio) {
        return () -> {
            SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                    usuario.getEmail(), "", List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
            try {
                prontos.countDown();
                assertTrue(inicio.await(10, TimeUnit.SECONDS));
                service.atualizar(usuario.getId(), dados(usuario, papel, ativo));
                return true;
            } catch (UltimoAdministradorException ex) {
                return false;
            } finally {
                SecurityContextHolder.clearContext();
            }
        };
    }

    private ResultActions alterar(Usuario usuario, Papel papel, boolean ativo) throws Exception {
        return mvc.perform(put("/api/usuarios/" + usuario.getId()).with(user("admin").roles("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(dados(usuario, papel, ativo))));
    }

    private UsuarioUpdateRequest dados(Usuario usuario, Papel papel, boolean ativo) {
        return new UsuarioUpdateRequest(usuario.getNome(), usuario.getEmail(), papel, ativo);
    }

    private Usuario usuario(int numero, Papel papel, boolean ativo) {
        return usuarios.saveAndFlush(new Usuario(null, "Administrador " + numero, "admin" + numero + "@teste.invalid",
                "8181818100" + numero, encoder.encode("senha-teste-123"), papel, ativo));
    }
}
