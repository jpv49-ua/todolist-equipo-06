package madstodolist.service;

import madstodolist.config.Mensajes;

import java.util.Arrays;

// Excepción de un servicio que puede llevar el código de su mensaje en messages.properties
// y sus argumentos, para que el controlador la muestre en el idioma del usuario (ver Mensajes).
// getMessage() es siempre el texto en español, como antes de haber idiomas.
public abstract class ExcepcionConCodigo extends RuntimeException {

    private final String codigo;
    private final Object[] argumentos;

    // Sin código: el mensaje se muestra tal cual, en cualquier idioma
    protected ExcepcionConCodigo(String mensaje) {
        super(mensaje);
        this.codigo = null;
        this.argumentos = new Object[0];
    }

    // Sin código y con la excepción que la causa
    protected ExcepcionConCodigo(String mensaje, Throwable causa) {
        super(mensaje, causa);
        this.codigo = null;
        this.argumentos = new Object[0];
    }

    // Con código. Los argumentos se pasan a texto, para que un id no salga como «12.345»
    protected ExcepcionConCodigo(String codigo, Object[] argumentos) {
        this(codigo, argumentos, null);
    }

    // Con código y con la excepción que la causa
    protected ExcepcionConCodigo(String codigo, Object[] argumentos, Throwable causa) {
        super(Mensajes.enEspanyol(codigo, comoTexto(argumentos)), causa);
        this.codigo = codigo;
        this.argumentos = comoTexto(argumentos);
    }

    // Para escribir los argumentos de un throw: args(email), args()
    public static Object[] args(Object... argumentos) {
        return argumentos;
    }

    private static Object[] comoTexto(Object[] argumentos) {
        return argumentos == null ? new Object[0]
                : Arrays.stream(argumentos).map(String::valueOf).toArray();
    }

    public String getCodigo() {
        return codigo;
    }

    public Object[] getArgumentos() {
        return argumentos.clone();
    }
}
