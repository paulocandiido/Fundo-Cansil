package com.curso.resources;

import com.curso.domains.dtos.AuthDTOs.*;
import com.curso.services.AuthService;
import com.curso.services.UsuarioAtualService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthResource {
    private final AuthService auth;
    private final UsuarioAtualService usuarioAtual;

    public AuthResource(AuthService auth, UsuarioAtualService usuarioAtual) {
        this.auth = auth;
        this.usuarioAtual = usuarioAtual;
    }

    @PostMapping("/cadastro")
    public ResponseEntity<UsuarioResponse> cadastro(@Valid @RequestBody CadastroRequest dados) {
        return ResponseEntity.status(HttpStatus.CREATED).body(auth.cadastrar(dados));
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest dados) {
        return auth.login(dados);
    }

    @GetMapping("/me")
    public UsuarioResponse me() {
        var usuario = usuarioAtual.obter();
        return new UsuarioResponse(usuario.getId(), usuario.getNome(), usuario.getEmail(), usuario.getPapel());
    }
}
