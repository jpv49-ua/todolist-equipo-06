package madstodolist.vista;

import madstodolist.config.Mensajes;
import madstodolist.config.WebConfig;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

// Fechas en forma relativa, como las muestra GitHub: «hace 5 min», «hace 3 días», en el idioma
// de la página (claves tiempo.* de messages.properties). Las plantillas lo usan como ${@tiempo.hace(...)}.
@Component("tiempo")
public class TiempoRelativo {

    // La fecha va en dd/MM/yyyy en todos los idiomas
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public String hace(LocalDateTime fecha) {
        return hace(fecha, LocalDateTime.now(), LocaleContextHolder.getLocale());
    }

    // En español
    String hace(LocalDateTime fecha, LocalDateTime ahora) {
        return hace(fecha, ahora, WebConfig.IDIOMA_POR_DEFECTO);
    }

    // Más de un mes atrás, o en el futuro, se muestra la fecha
    String hace(LocalDateTime fecha, LocalDateTime ahora, Locale idioma) {
        if (fecha == null) {
            return "";
        }
        Duration tiempo = Duration.between(fecha, ahora);
        if (tiempo.isNegative() || tiempo.toDays() > 30) {
            return texto(idioma, "tiempo.fecha", FECHA.format(fecha));
        }
        if (tiempo.toMinutes() < 1) {
            return texto(idioma, "tiempo.segundos");
        }
        if (tiempo.toHours() < 1) {
            return texto(idioma, "tiempo.minutos", tiempo.toMinutes());
        }
        if (tiempo.toDays() < 1) {
            long horas = tiempo.toHours();
            return horas == 1 ? texto(idioma, "tiempo.unaHora") : texto(idioma, "tiempo.horas", horas);
        }
        long dias = tiempo.toDays();
        return dias == 1 ? texto(idioma, "tiempo.ayer") : texto(idioma, "tiempo.dias", dias);
    }

    // Los números van como texto, para que MessageFormat no les ponga separador de miles
    private static String texto(Locale idioma, String codigo, Object... argumentos) {
        Object[] comoTexto = new Object[argumentos.length];
        for (int i = 0; i < argumentos.length; i++) {
            comoTexto[i] = String.valueOf(argumentos[i]);
        }
        return Mensajes.enIdioma(idioma, codigo, comoTexto);
    }
}
