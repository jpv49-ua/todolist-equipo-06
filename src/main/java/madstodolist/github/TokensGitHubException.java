package madstodolist.github;

import madstodolist.service.ExcepcionConCodigo;

// Error al guardar el token de GitHub de un usuario, en su idioma si lleva código
public class TokensGitHubException extends ExcepcionConCodigo {

    public TokensGitHubException(String message) {
        super(message);
    }

    public TokensGitHubException(String codigo, Object[] argumentos) {
        super(codigo, argumentos);
    }
}
