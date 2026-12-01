package com.curso.services;

import com.curso.domains.Usuario;
import com.curso.repositories.UsuarioRepository;
import com.curso.services.exceptions.ObjectNotFoundException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;

@Service
public class UsuarioAtualService {
    private final UsuarioRepository repo;

    public UsuarioAtualService(UsuarioRepository repo) { this.repo = repo; }

    public Usuario obter() {
        var autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacao == null) throw sessaoInvalida();
        if (autenticacao instanceof JwtAuthenticationToken token) {
            // O e-mail pode ser editado ou reutilizado; o ID do dono nunca muda.
            try {
                long id = Long.parseLong(String.valueOf((Object) token.getToken().getClaim("uid")));
                return repo.findById(id).filter(usuario -> usuario.getEmail().equalsIgnoreCase(autenticacao.getName()))
                        .orElseThrow(UsuarioAtualService::sessaoInvalida);
            } catch (IllegalArgumentException ex) {
                throw sessaoInvalida();
            }
        }
        return repo.findByEmailIgnoreCase(autenticacao.getName())
                .orElseThrow(() -> new ObjectNotFoundException("Usuário autenticado não encontrado"));
    }

    public Usuario bloquear() {
        return repo.bloquear(obter().getId())
                .orElseThrow(() -> new ObjectNotFoundException("Usuário não encontrado"));
    }

    private static BadCredentialsException sessaoInvalida() {
        return new BadCredentialsException("Sessão inválida. Entre novamente.");
    }
}
