package com.curso.services;

import com.curso.domains.Usuario;
import com.curso.domains.enums.Papel;
import com.curso.domains.dtos.UsuarioDTOs.*;
import com.curso.repositories.UsuarioRepository;
import com.curso.services.exceptions.ConflitoException;
import com.curso.services.exceptions.ObjectNotFoundException;
import com.curso.services.exceptions.UltimoAdministradorException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

@Service
@PreAuthorize("hasRole('ADMIN')")
public class UsuarioService {
    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;

    public UsuarioService(UsuarioRepository usuarios, PasswordEncoder encoder) {
        this.usuarios = usuarios;
        this.encoder = encoder;
    }

    @Transactional(readOnly = true)
    public List<UsuarioResponse> listar() {
        return usuarios.findAll(Sort.by("nome", "id")).stream().map(UsuarioService::resposta).toList();
    }

    @Transactional(readOnly = true)
    public UsuarioResponse buscar(Long id) {
        return resposta(entidade(id));
    }

    @Transactional
    public UsuarioResponse cadastrar(UsuarioCreateRequest dados) {
        validarSenha(dados.senha());
        String email = normalizarEmail(dados.email());
        String cpf = dados.cpf().replaceAll("\\D", "");
        validarEmailDisponivel(email, null);
        if (usuarios.existsByCpf(cpf)) throw new ConflitoException("E-mail ou CPF já cadastrado");
        Usuario usuario = new Usuario(null, dados.nome().trim(), email, cpf,
                encoder.encode(dados.senha()), dados.papel(), true);
        return salvar(usuario);
    }

    @Transactional
    public UsuarioResponse atualizar(Long id, UsuarioUpdateRequest dados) {
        // A mesma linha é bloqueada em todas as instâncias antes de consultar a contagem.
        // Bloquear somente o usuário permitiria rebaixar dois administradores simultaneamente.
        if (usuarios.bloquearAdministracao() == null) {
            throw new IllegalStateException("Bloqueio administrativo não configurado");
        }
        Usuario usuario = entidadeBloqueada(id);
        boolean permaneceAdministradorAtivo = dados.papel() == Papel.ADMIN && Boolean.TRUE.equals(dados.ativo());
        if (!permaneceAdministradorAtivo
                && usuarios.existsByIdAndPapelAndAtivoTrue(id, Papel.ADMIN)
                && usuarios.countByPapelAndAtivoTrue(Papel.ADMIN) <= 1) {
            throw new UltimoAdministradorException();
        }
        String email = normalizarEmail(dados.email());
        validarEmailDisponivel(email, id);
        usuario.setNome(dados.nome().trim());
        usuario.setEmail(email);
        usuario.setPapel(dados.papel());
        usuario.setAtivo(dados.ativo());
        return salvar(usuario);
    }

    @Transactional
    public void alterarSenha(Long id, AlterarSenhaRequest dados) {
        validarSenha(dados.senha());
        Usuario usuario = entidadeBloqueada(id);
        usuario.setSenhaHash(encoder.encode(dados.senha()));
        usuarios.saveAndFlush(usuario);
    }

    private Usuario entidade(Long id) {
        return usuarios.findById(id).orElseThrow(() -> new ObjectNotFoundException("Usuário não encontrado"));
    }

    private Usuario entidadeBloqueada(Long id) {
        return usuarios.bloquear(id).orElseThrow(() -> new ObjectNotFoundException("Usuário não encontrado"));
    }

    private void validarEmailDisponivel(String email, Long idAtual) {
        usuarios.findByEmailIgnoreCase(email).filter(usuario -> !usuario.getId().equals(idAtual))
                .ifPresent(usuario -> { throw new ConflitoException("E-mail ou CPF já cadastrado"); });
    }

    private UsuarioResponse salvar(Usuario usuario) {
        try {
            return resposta(usuarios.saveAndFlush(usuario));
        } catch (DataIntegrityViolationException ex) {
            throw new ConflitoException("E-mail ou CPF já cadastrado");
        }
    }

    private static String normalizarEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static void validarSenha(String senha) {
        if (senha == null || senha.isBlank() || senha.length() < 8
                || senha.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("A senha deve ter pelo menos 8 caracteres e no máximo 72 bytes UTF-8");
        }
    }

    private static UsuarioResponse resposta(Usuario usuario) {
        return new UsuarioResponse(usuario.getId(), usuario.getNome(), usuario.getEmail(),
                usuario.getPapel(), usuario.getAtivo());
    }
}
