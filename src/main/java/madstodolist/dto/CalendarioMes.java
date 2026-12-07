package madstodolist.dto;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;

// Un mes del calendario: semanas completas de lunes a domingo, con los días
// del final del mes anterior y del principio del siguiente para completarlas
public class CalendarioMes {

    // Lunes de la semana del día 1 del mes
    public static LocalDate primerDiaVisible(YearMonth mes) {
        return mes.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    // Domingo de la semana del último día del mes
    public static LocalDate ultimoDiaVisible(YearMonth mes) {
        return mes.atEndOfMonth().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
    }
}
