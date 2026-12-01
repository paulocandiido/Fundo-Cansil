package com.curso.security;

import com.curso.config.JwtProperties;
import com.curso.repositories.UsuarioRepository;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class JwtService {
    private final JwtEncoder encoder;
    private final JwtProperties properties;
    private final UsuarioRepository usuarios;

    public JwtService(JwtEncoder encoder, JwtProperties properties, UsuarioRepository usuarios) {
        this.encoder = encoder;
        this.properties = properties;
        this.usuarios = usuarios;
    }

    public String emitir(Authentication authentication) {
        var usuario = usuarios.findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new BadCredentialsException("Credenciais inválidas"));
        Instant emitidoEm = Instant.now();
        Instant expiraEm = emitidoEm.plus(properties.expiration());
        var authorities = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .issuedAt(emitidoEm)
                .expiresAt(expiraEm)
                .subject(authentication.getName())
                .claim("uid", usuario.getId())
                .claim("authorities", authorities)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    public long expiracaoEmSegundos() {
        return properties.expiration().toSeconds();
    }
}
