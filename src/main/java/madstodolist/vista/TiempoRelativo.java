package madstodolist.vista;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

// Fechas en forma relativa, como las muestra GitHub: «hace 5 min», «hace 3 días».
// Las plantillas lo usan como ${@tiempo.hace(...)}.
@Component("tiempo")
public class TiempoRelativo {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public String hace(LocalDateTime fecha) {
        return hace(fecha, LocalDateTime.now());
    }

    // Más de un mes atrás, o en el futuro, se muestra la fecha
    String hace(LocalDateTime fecha, LocalDateTime ahora) {
        if (fecha == null) {
            return "";
        }
        Duration tiempo = Duration.between(fecha, ahora);
        if (tiempo.isNegative() || tiempo.toDays() > 30) {
            return "el " + FECHA.format(fecha);
        }
        if (tiempo.toMinutes() < 1) {
            return "hace unos segundos";
        }
        if (tiempo.toHours() < 1) {
            return "hace " + tiempo.toMinutes() + " min";
        }
        if (tiempo.toDays() < 1) {
            long horas = tiempo.toHours();
            return horas == 1 ? "hace 1 hora" : "hace " + horas + " horas";
        }
        long dias = tiempo.toDays();
        return dias == 1 ? "ayer" : "hace " + dias + " días";
    }
}
