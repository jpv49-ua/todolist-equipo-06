package madstodolist.service;

public class HitoServiceException extends ExcepcionConCodigo {

    public HitoServiceException(String message) {
        super(message);
    }

    // Con el código del mensaje en messages.properties y sus argumentos (ver ExcepcionConCodigo)
    public HitoServiceException(String codigo, Object[] argumentos) {
        super(codigo, argumentos);
    }
}
