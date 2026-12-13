package madstodolist.service;

public class UsuarioServiceException extends ExcepcionConCodigo {

    public UsuarioServiceException(String message) {
        super(message);
    }

    // Con el código del mensaje en messages.properties y sus argumentos (ver ExcepcionConCodigo)
    public UsuarioServiceException(String codigo, Object[] argumentos) {
        super(codigo, argumentos);
    }
}
