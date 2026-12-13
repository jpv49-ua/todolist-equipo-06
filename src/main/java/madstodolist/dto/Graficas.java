package madstodolist.dto;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;

// Utilidades comunes de las gráficas de las estadísticas
public final class Graficas {

    // Número de semanas de las gráficas de vencimientos y de evolución
    public static final int SEMANAS = 8;

    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM");

    private Graficas() {
    }

    // Una tarea pendiente: por hacer o en progreso (ni hecha ni descartada)
    public static boolean pendiente(TareaData tarea) {
        return tarea.getEstado() == null || !tarea.getEstado().isCerrada();
    }

    // Ancho de una barra (en %) respecto a la más larga, con dos decimales. 0 si no hay ninguna
    public static double ancho(int valor, int maximo) {
        if (maximo <= 0) {
            return 0.0;
        }
        return Math.round(10000.0 * valor / maximo) / 100.0;
    }

    // Lunes de la semana del día
    public static LocalDate lunes(LocalDate dia) {
        return dia.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    // Etiqueta de una semana: la fecha de su lunes, «14/12»
    public static String etiqueta(LocalDate lunes) {
        return lunes.format(DIA_MES);
    }
}
