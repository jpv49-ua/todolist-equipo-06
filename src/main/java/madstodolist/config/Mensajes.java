package madstodolist.config;

import madstodolist.service.ExcepcionConCodigo;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;

import java.text.MessageFormat;
import java.util.Locale;
import java.util.ResourceBundle;

// Textos de los controladores (mensajes flash, error, mensaje, aviso) en el idioma de la
// petición, sacados de messages.properties / messages_en.properties. Ver «Idiomas» en el README.
@Component
public class Mensajes {

    // Sin idioma de respaldo: para un idioma se busca messages_<idioma>.properties y, si no existe
    // (el español), messages.properties; nunca el fichero del idioma del sistema (en un servidor
    // en inglés, Locale.getDefault() llevaría a messages_en.properties). Desde Java 9 los
    // .properties se leen en UTF-8.
    private static final ResourceBundle.Control SIN_RESPALDO =
            ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_PROPERTIES);

    private final MessageSource messageSource;

    public Mensajes(MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    // El texto del código en el idioma actual; {0}, {1}... se sustituyen por los argumentos
    public String texto(String codigo, Object... argumentos) {
        return messageSource.getMessage(codigo, argumentos, LocaleContextHolder.getLocale());
    }

    // El error de una excepción de un servicio para mostrarlo al usuario: traducido si tiene
    // código y, si no, su mensaje tal cual
    public String error(RuntimeException e) {
        if (e instanceof ExcepcionConCodigo && ((ExcepcionConCodigo) e).getCodigo() != null) {
            ExcepcionConCodigo conCodigo = (ExcepcionConCodigo) e;
            return texto(conCodigo.getCodigo(), conCodigo.getArgumentos());
        }
        return e.getMessage();
    }

    // El texto del código en español (messages.properties): el getMessage() de las excepciones
    // de los servicios, sea cual sea el idioma de la petición o del sistema
    public static String enEspanyol(String codigo, Object... argumentos) {
        return enIdioma(WebConfig.IDIOMA_POR_DEFECTO, codigo, argumentos);
    }

    // El texto del código en un idioma dado, sin pasar por Spring, formateado como lo hace Spring:
    // sin argumentos, tal cual; con argumentos, con MessageFormat
    public static String enIdioma(Locale idioma, String codigo, Object... argumentos) {
        Locale soloIdioma = new Locale(idioma.getLanguage());
        String patron = ResourceBundle.getBundle("messages", soloIdioma, SIN_RESPALDO).getString(codigo);
        if (argumentos == null || argumentos.length == 0) {
            return patron;
        }
        return new MessageFormat(patron, soloIdioma).format(argumentos);
    }
}
