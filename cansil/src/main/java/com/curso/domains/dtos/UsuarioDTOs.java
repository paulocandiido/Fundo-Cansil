package com.curso.domains.dtos;

import com.curso.domains.enums.Papel;
import jakarta.validation.constraints.*;

public final class UsuarioDTOs {
    private UsuarioDTOs() {}

    public record UsuarioCreateRequest(
            @NotBlank @Size(max = 120) String nome,
            @NotBlank @Email @Size(max = 160) String email,
            @NotBlank @Pattern(regexp = "(?:[0-9]{11}|[0-9]{3}\\.[0-9]{3}\\.[0-9]{3}-[0-9]{2})") String cpf,
            @NotBlank @Size(min = 8, max = 72) String senha,
            @NotNull Papel papel) {}

    public record UsuarioUpdateRequest(
            @NotBlank @Size(max = 120) String nome,
            @NotBlank @Email @Size(max = 160) String email,
            @NotNull Papel papel,
            @NotNull Boolean ativo) {}

    public record AlterarSenhaRequest(@NotBlank @Size(min = 8, max = 72) String senha) {}

    public record UsuarioResponse(Long id, String nome, String email, Papel papel, Boolean ativo) {}
}
