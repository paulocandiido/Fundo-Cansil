package com.curso.security;

import com.curso.config.JwtProperties;
import com.curso.domains.Usuario;
import com.curso.repositories.UsuarioRepository;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JwtServiceTest {
    private static final String SECRET = "chave-de-testes-com-mais-de-trinta-e-dois-bytes";
    private static final String ISSUER = "fundo-cansil-test";

    @Test
    void emiteClaimsAssinadasComIssuerEAutoridades() {
        JwtProperties properties = new JwtProperties(SECRET, Duration.ofMinutes(5), ISSUER);
        JwtEncoder encoder = encoder(SECRET);
        JwtService service = new JwtService(encoder, properties, usuarios());
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                "u@teste.com", null, List.of(() -> "ROLE_USER"));

        Jwt token = decoder(SECRET, ISSUER).decode(service.emitir(authentication));

        assertEquals("u@teste.com", token.getSubject());
        assertEquals(7L, ((Number) token.getClaim("uid")).longValue());
        assertEquals(ISSUER, token.getClaimAsString("iss"));
        assertEquals(List.of("ROLE_USER"), token.getClaimAsStringList("authorities"));
        assertNotNull(token.getIssuedAt());
        assertNotNull(token.getExpiresAt());
    }

    @Test
    void rejeitaAssinaturaInvalida() {
        JwtService service = new JwtService(encoder(SECRET),
                new JwtProperties(SECRET, Duration.ofMinutes(5), ISSUER), usuarios());
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                "u@teste.com", null, List.of(() -> "ROLE_USER"));
        String outroSegredo = "outra-chave-de-testes-com-mais-de-trinta-e-dois";

        assertThrows(JwtException.class,
                () -> decoder(outroSegredo, ISSUER).decode(service.emitir(authentication)));
    }

    @Test
    void rejeitaTokenExpirado() {
        JwtEncoder encoder = encoder(SECRET);
        Instant agora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(ISSUER).subject("u@teste.com")
                .issuedAt(agora.minusSeconds(120)).expiresAt(agora.minusSeconds(60))
                .claim("authorities", List.of("ROLE_USER")).build();
        String token = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).type("JWT").build(), claims)).getTokenValue();

        assertThrows(JwtException.class, () -> decoder(SECRET, ISSUER).decode(token));
    }

    private static JwtEncoder encoder(String secret) {
        var key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        return new NimbusJwtEncoder(new ImmutableSecret<>(key));
    }

    private static UsuarioRepository usuarios() {
        UsuarioRepository usuarios = mock(UsuarioRepository.class);
        when(usuarios.findByEmailIgnoreCase("u@teste.com")).thenReturn(
                Optional.of(new Usuario(7L, "Teste", "u@teste.com", "12345678901", "hash")));
        return usuarios;
    }

    private static JwtDecoder decoder(String secret, String issuer) {
        var key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(issuer));
        return decoder;
    }
}
