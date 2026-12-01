package com.curso.resources;

import com.curso.domains.dtos.AuthDTOs;
import com.curso.domains.dtos.UsuarioDTOs.*;
import com.curso.services.UsuarioAtualService;
import com.curso.services.UsuarioService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

@RestController
@RequestMapping("/api/usuarios")
@PreAuthorize("hasRole('ADMIN')")
public class UsuarioResource {
    private final UsuarioAtualService usuarioAtual;
    private final UsuarioService usuarios;

    public UsuarioResource(UsuarioAtualService usuarioAtual, UsuarioService usuarios) {
        this.usuarioAtual = usuarioAtual;
        this.usuarios = usuarios;
    }

    @GetMapping
    public List<UsuarioResponse> listar() { return usuarios.listar(); }

    @GetMapping("/{id}")
    public UsuarioResponse buscar(@PathVariable Long id) { return usuarios.buscar(id); }

    @PostMapping
    public ResponseEntity<UsuarioResponse> cadastrar(@Valid @RequestBody UsuarioCreateRequest dados) {
        UsuarioResponse criado = usuarios.cadastrar(dados);
        var location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(criado.id()).toUri();
        return ResponseEntity.created(location).body(criado);
    }

    @PutMapping("/{id}")
    public UsuarioResponse atualizar(@PathVariable Long id, @Valid @RequestBody UsuarioUpdateRequest dados) {
        return usuarios.atualizar(id, dados);
    }

    @PutMapping("/{id}/senha")
    public ResponseEntity<Void> alterarSenha(@PathVariable Long id, @Valid @RequestBody AlterarSenhaRequest dados) {
        usuarios.alterarSenha(id, dados);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public AuthDTOs.UsuarioResponse me() {
        var usuario = usuarioAtual.obter();
        return new AuthDTOs.UsuarioResponse(usuario.getId(), usuario.getNome(), usuario.getEmail(), usuario.getPapel());
    }
}
