package madstodolist.service;

public class TareaServiceException extends ExcepcionConCodigo {

    public TareaServiceException(String message) {
        super(message);
    }

    // Con el código del mensaje en messages.properties y sus argumentos (ver ExcepcionConCodigo)
    public TareaServiceException(String codigo, Object[] argumentos) {
        super(codigo, argumentos);
    }
}
