package madstodolist.service;

public class SolicitudEquipoServiceException extends ExcepcionConCodigo {

    public SolicitudEquipoServiceException(String mensaje) {
        super(mensaje);
    }

    // Con el código del mensaje en messages.properties y sus argumentos (ver ExcepcionConCodigo)
    public SolicitudEquipoServiceException(String codigo, Object[] argumentos) {
        super(codigo, argumentos);
    }
}
