package madstodolist.dto;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

// Un mes del calendario: semanas completas de lunes a domingo, con los días
// del final del mes anterior y del principio del siguiente para completarlas
public class CalendarioMes {

    private final YearMonth mes;
    private final List<List<DiaCalendario>> semanas = new ArrayList<>();

    public CalendarioMes(YearMonth mes, LocalDate hoy, List<TareaData> tareas) {
        this.mes = mes;
        LocalDate ultimo = ultimoDiaVisible(mes);
        for (LocalDate lunes = primerDiaVisible(mes); !lunes.isAfter(ultimo); lunes = lunes.plusWeeks(1)) {
            List<DiaCalendario> semana = new ArrayList<>();
            for (int i = 0; i < 7; i++) {
                LocalDate fecha = lunes.plusDays(i);
                List<TareaData> tareasDelDia = tareas.stream()
                        .filter(tarea -> tarea.seSolapaCon(fecha, fecha))
                        .collect(Collectors.toList());
                semana.add(new DiaCalendario(fecha, YearMonth.from(fecha).equals(mes), fecha.equals(hoy), tareasDelDia));
            }
            semanas.add(semana);
        }
    }

    // Lunes de la semana del día 1 del mes
    public static LocalDate primerDiaVisible(YearMonth mes) {
        return mes.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    // Domingo de la semana del último día del mes
    public static LocalDate ultimoDiaVisible(YearMonth mes) {
        return mes.atEndOfMonth().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
    }

    public YearMonth getMes() {
        return mes;
    }

    // «Diciembre de 2026»: siempre en español, sea cual sea el idioma del navegador
    public String getTitulo() {
        String nombre = mes.getMonth().getDisplayName(TextStyle.FULL_STANDALONE, new Locale("es", "ES"));
        return Character.toUpperCase(nombre.charAt(0)) + nombre.substring(1) + " de " + mes.getYear();
    }

    public YearMonth getMesAnterior() {
        return mes.minusMonths(1);
    }

    public YearMonth getMesSiguiente() {
        return mes.plusMonths(1);
    }

    public List<List<DiaCalendario>> getSemanas() {
        return semanas;
    }
}
