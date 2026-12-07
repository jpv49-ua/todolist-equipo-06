package madstodolist.dto;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

// Un mes del calendario: semanas completas de lunes a domingo, con los días
// del final del mes anterior y del principio del siguiente para completarlas
public class CalendarioMes {

    private final List<List<DiaCalendario>> semanas = new ArrayList<>();

    public CalendarioMes(YearMonth mes, LocalDate hoy, List<TareaData> tareas) {
        LocalDate ultimo = ultimoDiaVisible(mes);
        for (LocalDate lunes = primerDiaVisible(mes); !lunes.isAfter(ultimo); lunes = lunes.plusWeeks(1)) {
            List<DiaCalendario> semana = new ArrayList<>();
            for (int i = 0; i < 7; i++) {
                LocalDate fecha = lunes.plusDays(i);
                List<TareaData> tareasDelDia = tareas.stream()
                        .filter(tarea -> ocupaElDia(tarea, fecha))
                        .collect(Collectors.toList());
                semana.add(new DiaCalendario(fecha, YearMonth.from(fecha).equals(mes), fecha.equals(hoy), tareasDelDia));
            }
            semanas.add(semana);
        }
    }

    // Una tarea ocupa del inicio al fin; si solo tiene una fecha, ocupa ese día
    private static boolean ocupaElDia(TareaData tarea, LocalDate fecha) {
        LocalDate inicio = tarea.getFechaInicio() != null ? tarea.getFechaInicio() : tarea.getFechaFin();
        LocalDate fin = tarea.getFechaFin() != null ? tarea.getFechaFin() : tarea.getFechaInicio();
        return inicio != null && !fecha.isBefore(inicio) && !fecha.isAfter(fin);
    }

    // Lunes de la semana del día 1 del mes
    public static LocalDate primerDiaVisible(YearMonth mes) {
        return mes.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    // Domingo de la semana del último día del mes
    public static LocalDate ultimoDiaVisible(YearMonth mes) {
        return mes.atEndOfMonth().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
    }

    public List<List<DiaCalendario>> getSemanas() {
        return semanas;
    }
}
