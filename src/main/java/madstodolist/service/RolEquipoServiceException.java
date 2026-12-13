package madstodolist.service;

public class RolEquipoServiceException extends ExcepcionConCodigo {

    public RolEquipoServiceException(String mensaje) {
        super(mensaje);
    }

    // Con el código del mensaje en messages.properties y sus argumentos (ver ExcepcionConCodigo)
    public RolEquipoServiceException(String codigo, Object[] argumentos) {
        super(codigo, argumentos);
    }
}
