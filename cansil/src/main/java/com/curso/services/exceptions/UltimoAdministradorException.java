package com.curso.services.exceptions;

public class UltimoAdministradorException extends ConflitoException {
    public static final String CODIGO = "ULTIMO_ADMINISTRADOR";

    public UltimoAdministradorException() {
        super("O sistema deve manter pelo menos um administrador ativo. Cadastre ou ative outro administrador antes de alterar esta conta.");
    }
}
