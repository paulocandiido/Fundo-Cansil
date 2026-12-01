package com.curso.config;

import com.curso.domains.Usuario;
import com.curso.domains.enums.Papel;
import com.curso.domains.dtos.UsuarioDTOs.UsuarioCreateRequest;
import com.curso.repositories.UsuarioRepository;
import jakarta.annotation.PostConstruct;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Locale;
import java.nio.charset.StandardCharsets;

@Configuration
@Profile("dev")
public class AdminInitializer {
    private static final Logger log = LoggerFactory.getLogger(AdminInitializer.class);
    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final Validator validator;
    private final String nome;
    private final String email;
    private final String cpf;
    private final String senha;

    public AdminInitializer(UsuarioRepository usuarios,
                            PasswordEncoder encoder,
                            Validator validator,
                            @Value("${app.bootstrap.admin.name:Administrador}") String nome,
                            @Value("${app.bootstrap.admin.email:admin@fundocansil.local}") String email,
                            @Value("${app.bootstrap.admin.cpf:00000000000}") String cpf,
                            @Value("${app.bootstrap.admin.password:}") String senha) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.validator = validator;
        this.nome = nome;
        this.email = email;
        this.cpf = cpf;
        this.senha = senha;
    }

    @PostConstruct
    public void criarAdministradorInicial() {
        if (senha == null || senha.isBlank()) {
            return;
        }
        if (senha.length() < 8 || senha.getBytes(StandardCharsets.UTF_8).length > 72) {
            log.warn("Administrador inicial não criado: a senha deve ter pelo menos 8 caracteres e até 72 bytes UTF-8. A API continuará disponível.");
            return;
        }
        String emailNormalizado = normalizarTexto(email).toLowerCase(Locale.ROOT);
        String nomeNormalizado = normalizarTexto(nome);
        String cpfNormalizado = normalizarTexto(cpf).replaceAll("\\D", "");
        var dados = new UsuarioCreateRequest(nomeNormalizado, emailNormalizado, cpfNormalizado, senha, Papel.ADMIN);
        if (!validator.validate(dados).isEmpty()) {
            log.warn("Administrador inicial não criado: confira nome, e-mail, CPF e os limites de senha. A API continuará disponível.");
            return;
        }
        if (usuarios.findByEmailIgnoreCase(emailNormalizado).isPresent()) {
            return;
        }
        if (usuarios.existsByCpf(cpfNormalizado)) {
            log.warn("Administrador inicial não criado: CPF já cadastrado em outra conta. Nenhuma conta foi alterada e a API continuará disponível.");
            return;
        }
        Usuario admin = new Usuario(null, nomeNormalizado, emailNormalizado, cpfNormalizado,
                encoder.encode(senha), Papel.ADMIN, true);
        try {
            // Uma segunda instância pode cadastrar os mesmos dados após as consultas acima.
            usuarios.saveAndFlush(admin);
        } catch (DataIntegrityViolationException ex) {
            log.warn("Administrador inicial não criado: conflito nos dados de cadastro. Nenhuma conta foi alterada e a API continuará disponível.");
        }
    }

    private static String normalizarTexto(String valor) {
        return valor == null ? "" : valor.trim();
    }
}
