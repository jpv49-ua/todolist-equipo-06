package madstodolist.service;

public class CategoriaServiceException extends ExcepcionConCodigo {

    public CategoriaServiceException(String message) {
        super(message);
    }

    // Con el código del mensaje en messages.properties y sus argumentos (ver ExcepcionConCodigo)
    public CategoriaServiceException(String codigo, Object[] argumentos) {
        super(codigo, argumentos);
    }
}
