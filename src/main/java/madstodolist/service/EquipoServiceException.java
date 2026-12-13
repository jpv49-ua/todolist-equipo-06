package madstodolist.service;

public class EquipoServiceException extends ExcepcionConCodigo {

    public EquipoServiceException(String mensaje) {
        super(mensaje);
    }

    // Con el código del mensaje en messages.properties y sus argumentos (ver ExcepcionConCodigo)
    public EquipoServiceException(String codigo, Object[] argumentos) {
        super(codigo, argumentos);
    }
}
