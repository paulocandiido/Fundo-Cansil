package com.curso.resources;

import com.curso.cansil.CansilApplication;
import com.curso.config.JwtProperties;
import com.curso.domains.Usuario;
import com.curso.domains.enums.Papel;
import com.curso.repositories.UsuarioRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = CansilApplication.class)
@AutoConfigureMockMvc
class AuthResourceIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UsuarioRepository usuarios;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtDecoder decoder;
    @Autowired JwtEncoder jwtEncoder;
    @Autowired JwtProperties jwtProperties;

    @Test
    void cadastroLoginJwtMeEProtecaoCompleta() throws Exception {
        String cadastro = """
                {"nome":"Ana","email":"ana-seguranca@teste.com","cpf":"81818181811","senha":"segredo123"}
                """;
        mvc.perform(post("/api/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content(cadastro))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.papel").value("USER"))
                .andExpect(jsonPath("$.cpf").doesNotExist())
                .andExpect(jsonPath("$.senha").doesNotExist())
                .andExpect(content().string(not(containsString("segredo123"))));
        Usuario persistido = usuarios.findByEmailIgnoreCase("ana-seguranca@teste.com").orElseThrow();
        assertNotEquals("segredo123", persistido.getSenhaHash());
        assertTrue(encoder.matches("segredo123", persistido.getSenhaHash()));
        assertEquals(Papel.USER, persistido.getPapel());
        assertTrue(persistido.isAtivo());

        String token = login("ana-seguranca@teste.com", "segredo123");
        Jwt jwt = decoder.decode(token);
        assertEquals("ana-seguranca@teste.com", jwt.getSubject());
        assertEquals("fundo-cansil-test", jwt.getClaimAsString("iss"));
        assertEquals(List.of("ROLE_USER"), jwt.getClaimAsStringList("authorities"));
        assertEquals("HS256", jwt.getHeaders().get("alg"));

        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Ana"))
                .andExpect(jsonPath("$.email").value("ana-seguranca@teste.com"))
                .andExpect(jsonPath("$.papel").value("USER"))
                .andExpect(jsonPath("$.cpf").doesNotExist())
                .andExpect(jsonPath("$.senhaHash").doesNotExist());
        mvc.perform(get("/api/carteira").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void loginIncorretoAcessoSemTokenETokenAdulteradoRetornam401() throws Exception {
        criarUsuario("jwt-invalido@teste.com", "82828282822", Papel.USER, true, "segredo123");
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"jwt-invalido@teste.com\",\"senha\":\"incorreta\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Credenciais inválidas"));
        mvc.perform(get("/api/carteira"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Não autenticado"));

        String token = login("jwt-invalido@teste.com", "segredo123");
        String[] partes = token.split("\\.");
        char primeiro = partes[2].charAt(0) == 'A' ? 'B' : 'A';
        partes[2] = primeiro + partes[2].substring(1);
        mvc.perform(get("/api/carteira").header("Authorization", "Bearer " + String.join(".", partes)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenExpiradoRetorna401() throws Exception {
        Instant agora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(jwtProperties.issuer()).subject("expirado@teste.com")
                .issuedAt(agora.minusSeconds(120)).expiresAt(agora.minusSeconds(60))
                .claim("authorities", List.of("ROLE_USER")).build();
        String expirado = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).type("JWT").build(), claims)).getTokenValue();

        mvc.perform(get("/api/carteira").header("Authorization", "Bearer " + expirado))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void usuarioNaoPodeExcluirRecursoAdministrativoMasAdminPode() throws Exception {
        criarUsuario("user-papel@teste.com", "83838383833", Papel.USER, true, "segredo123");
        String userToken = login("user-papel@teste.com", "segredo123");
        mvc.perform(delete("/api/produto/999999").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Acesso negado"));

        criarUsuario("admin-papel@teste.com", "84848484844", Papel.ADMIN, true, "segredo123");
        String adminToken = login("admin-papel@teste.com", "segredo123");
        mvc.perform(delete("/api/produto/999999").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void usuarioInativoNaoConsegueEntrar() throws Exception {
        criarUsuario("inativo@teste.com", "85858585855", Papel.USER, false, "segredo123");
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"inativo@teste.com\",\"senha\":\"segredo123\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Credenciais inválidas"));
    }

    @Test
    void cadastroDuplicadoEJsonInvalidoNaoVazamDados() throws Exception {
        String body = "{\"nome\":\"Ana\",\"email\":\"duplicado-seguranca@teste.com\",\"cpf\":\"86868686866\",\"senha\":\"segredo123\"}";
        mvc.perform(post("/api/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/auth/cadastro").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict())
                .andExpect(content().string(not(containsString("86868686866"))));
        mvc.perform(post("/api/auth/cadastro").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"senha\":\"segredo-nao-expor\","))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("JSON inválido ou tipo de campo incompatível"))
                .andExpect(content().string(not(containsString("segredo-nao-expor"))));
    }

    private Usuario criarUsuario(String email, String cpf, Papel papel, boolean ativo, String senha) {
        return usuarios.saveAndFlush(new Usuario(null, "Teste", email, cpf, encoder.encode(senha), papel, ativo));
    }

    private String login(String email, String senha) throws Exception {
        var resposta = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(java.util.Map.of("email", email, "senha", senha))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.expiraEmSegundos").value(3600))
                .andReturn();
        return json.readTree(resposta.getResponse().getContentAsString()).get("token").asText();
    }
}
