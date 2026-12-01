package com.curso.resources;

import com.curso.cansil.CansilApplication;
import com.curso.domains.Usuario;
import com.curso.domains.dtos.UsuarioDTOs.UsuarioUpdateRequest;
import com.curso.domains.enums.Papel;
import com.curso.repositories.UsuarioRepository;
import com.curso.services.UsuarioService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

@SpringBootTest(classes = CansilApplication.class)
@AutoConfigureMockMvc
@Transactional
class UsuarioResourceIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UsuarioRepository usuarios;
    @Autowired UsuarioService service;
    @Autowired PasswordEncoder encoder;

    private static final String CRIACAO = """
            {"nome":" Operador Aula 14 ","email":"OPERADOR-AULA14@TESTE.INVALID",
             "cpf":"919.191.910-01","senha":"senha-teste-123","papel":"USER"}
            """;

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminCriaListaEConsultaUsuariosComDtoSeguroEHashBcrypt() throws Exception {
        var result = mvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON).content(CRIACAO))
                .andExpect(status().isCreated()).andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.nome").value("Operador Aula 14"))
                .andExpect(jsonPath("$.email").value("operador-aula14@teste.invalid"))
                .andExpect(jsonPath("$.papel").value("USER"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.cpf").doesNotExist())
                .andExpect(jsonPath("$.senha").doesNotExist())
                .andExpect(jsonPath("$.senhaHash").doesNotExist()).andReturn();
        long id = json.readTree(result.getResponse().getContentAsString()).get("id").asLong();
        Usuario salvo = usuarios.findById(id).orElseThrow();
        assertTrue(encoder.matches("senha-teste-123", salvo.getSenhaHash()));
        assertNotEquals("senha-teste-123", salvo.getSenhaHash());
        assertEquals("91919191001", salvo.getCpf());
        mvc.perform(get("/api/usuarios/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(true)).andExpect(jsonPath("$.senhaHash").doesNotExist());
        mvc.perform(get("/api/usuarios")).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("senhaHash"))))
                .andExpect(content().string(not(containsString(salvo.getSenhaHash()))));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void edicaoAlteraPapelEEstadoSemTrocarCpfOuSenha() throws Exception {
        Usuario salvo = usuario("edicao-aula14@teste.invalid", "91919191002", Papel.USER);
        String hash = salvo.getSenhaHash();
        mvc.perform(put("/api/usuarios/" + salvo.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new UsuarioUpdateRequest("Novo nome",
                                "NOVO-AULA14@TESTE.INVALID", Papel.ADMIN, false))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.papel").value("ADMIN"))
                .andExpect(jsonPath("$.ativo").value(false));
        Usuario atualizado = usuarios.findById(salvo.getId()).orElseThrow();
        assertEquals(hash, atualizado.getSenhaHash());
        assertEquals("91919191002", atualizado.getCpf());
        login("novo-aula14@teste.invalid", "senha-teste-123", 401);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void trocaDeSenhaRejeitaAntigaEAceitaNovaComHashNovo() throws Exception {
        Usuario salvo = usuario("senha-aula14@teste.invalid", "91919191003", Papel.USER);
        String hash = salvo.getSenhaHash();
        mvc.perform(put("/api/usuarios/" + salvo.getId() + "/senha").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"senha\":\"nova-senha-teste\"}"))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        assertNotEquals(hash, usuarios.findById(salvo.getId()).orElseThrow().getSenhaHash());
        login(salvo.getEmail(), "senha-teste-123", 401);
        login(salvo.getEmail(), "nova-senha-teste", 200);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void duplicidadeEValidacaoNaoExibemDadosSensiveis() throws Exception {
        mvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON).content(CRIACAO))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON).content(CRIACAO))
                .andExpect(status().isConflict()).andExpect(content().string(not(containsString("91919191001"))));
        var outra = usuario("outra-aula14@teste.invalid", "91919191004", Papel.USER);
        mvc.perform(put("/api/usuarios/" + outra.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Outra\",\"email\":\"OPERADOR-AULA14@TESTE.INVALID\",\"papel\":\"USER\",\"ativo\":true}"))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/usuarios/" + outra.getId() + "/senha").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("senha", "é".repeat(37)))))
                .andExpect(status().isBadRequest()).andExpect(content().string(not(containsString("é".repeat(37)))));
        mvc.perform(post("/api/usuarios").contentType(MediaType.APPLICATION_JSON)
                        .content(CRIACAO.replace("\"USER\"", "\"SUPERADMIN\"")))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/usuarios/" + outra.getId() + "/senha").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"senha\":\"curta\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void anonimoRecebe401EmTodaAdministracao() throws Exception { verificarAdministracao(401); }

    @Test
    @WithMockUser(roles = "USER")
    void userRecebe403EmTodaAdministracao() throws Exception {
        verificarAdministracao(403);
    }

    @Test
    @WithMockUser(roles = "USER")
    void userNaoPodeChamarServicoAdministrativoDiretamente() {
        assertThrows(AccessDeniedException.class, () -> service.listar());
    }

    @Test
    @WithMockUser(roles = "USER")
    void userConsultaProdutosEGruposMasNaoEscreve() throws Exception {
        mvc.perform(get("/api/produto")).andExpect(status().isOk());
        mvc.perform(get("/api/grupoproduto")).andExpect(status().isOk());
        String produto = "{\"descricao\":\"Produto\",\"codigoBarra\":\"aula14\",\"grupoProdutoId\":1,\"status\":1,\"valorUnitario\":10}";
        String grupo = "{\"descricao\":\"Grupo\",\"status\":1}";
        for (String recurso : new String[]{"produto", "grupoproduto"}) {
            String body = recurso.equals("produto") ? produto : grupo;
            String id = recurso.equals("produto") ? "idProduto" : "id";
            mvc.perform(post("/api/" + recurso).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isForbidden()).andExpect(jsonPath("$.message").value("Acesso negado"));
            mvc.perform(put("/api/" + recurso + "/999999").contentType(MediaType.APPLICATION_JSON)
                            .content(body.replaceFirst("\\{", "{\"" + id + "\":999999,")))
                    .andExpect(status().isForbidden());
            mvc.perform(delete("/api/" + recurso + "/999999")).andExpect(status().isForbidden());
        }
    }

    @Test
    void jwtRealAdminPodeGerenciarEUserMantemOperacoesProprias() throws Exception {
        Usuario admin = usuario("admin-aula14@teste.invalid", "91919191005", Papel.ADMIN);
        Usuario user = usuario("user-aula14@teste.invalid", "91919191006", Papel.USER);
        String adminToken = login(admin.getEmail(), "senha-teste-123", 200);
        String userToken = login(user.getEmail(), "senha-teste-123", 200);
        mvc.perform(get("/api/usuarios").header("Authorization", "Bearer " + adminToken)).andExpect(status().isOk());
        mvc.perform(get("/api/usuarios").header("Authorization", "Bearer " + userToken)).andExpect(status().isForbidden());
        for (String rota : new String[]{"/api/auth/me", "/api/usuarios/me", "/api/carteira", "/api/transacoes", "/api/corretoras"}) {
            mvc.perform(get(rota).header("Authorization", "Bearer " + userToken)).andExpect(status().isOk());
        }
    }

    @Test
    void cadastroPublicoNaoPermiteEscolherAdminOuDesativarConta() throws Exception {
        String body = CRIACAO.replace("919.191.910-01", "91919191007")
                .replace("OPERADOR-AULA14@TESTE.INVALID", "publico-aula14@teste.invalid")
                .replace("\"USER\"", "\"ADMIN\"").replace("}\n", ",\"ativo\":false}\n");
        mvc.perform(post("/api/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.papel").value("USER"));
        var salvo = usuarios.findByEmailIgnoreCase("publico-aula14@teste.invalid").orElseThrow();
        assertEquals(Papel.USER, salvo.getPapel());
        assertTrue(salvo.isAtivo());
    }

    @Test
    void tokenAntigoNaoAssumeOutraContaQuandoEmailEReutilizado() throws Exception {
        Usuario original = usuario("original-aula14@teste.invalid", "91919191008", Papel.USER);
        String tokenAntigo = login(original.getEmail(), "senha-teste-123", 200);
        mvc.perform(put("/api/usuarios/" + original.getId()).with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Original\",\"email\":\"alterado-aula14@teste.invalid\",\"papel\":\"USER\",\"ativo\":true}"))
                .andExpect(status().isOk());
        usuario("original-aula14@teste.invalid", "91919191009", Papel.USER);
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + tokenAntigo))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/carteira").header("Authorization", "Bearer " + tokenAntigo))
                .andExpect(status().isUnauthorized());
        String novoToken = login("alterado-aula14@teste.invalid", "senha-teste-123", 200);
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + novoToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(original.getId()));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void usuarioInexistenteRetorna404ENaoHaExclusaoDeIdentidades() throws Exception {
        mvc.perform(get("/api/usuarios/99999999")).andExpect(status().isNotFound());
        mvc.perform(delete("/api/usuarios/99999999")).andExpect(status().isMethodNotAllowed());
    }

    private void verificarAdministracao(int status) throws Exception {
        MockHttpServletRequestBuilder[] pedidos = {
                get("/api/usuarios"), get("/api/usuarios/999999"),
                post("/api/usuarios").contentType(MediaType.APPLICATION_JSON).content(CRIACAO),
                put("/api/usuarios/999999").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Teste\",\"email\":\"aula14@teste.invalid\",\"papel\":\"USER\",\"ativo\":true}"),
                put("/api/usuarios/999999/senha").contentType(MediaType.APPLICATION_JSON).content("{\"senha\":\"senha-teste-123\"}")};
        for (var pedido : pedidos) mvc.perform(pedido).andExpect(status().is(status));
    }

    private Usuario usuario(String email, String cpf, Papel papel) {
        return usuarios.saveAndFlush(new Usuario(null, "Teste Aula 14", email, cpf, encoder.encode("senha-teste-123"), papel, true));
    }

    private String login(String email, String senha, int esperado) throws Exception {
        var resultado = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", email, "senha", senha))))
                .andExpect(status().is(esperado)).andReturn();
        return esperado == 200 ? json.readTree(resultado.getResponse().getContentAsString()).get("token").asText() : null;
    }
}
