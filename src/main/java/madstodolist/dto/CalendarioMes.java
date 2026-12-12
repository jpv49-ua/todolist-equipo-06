package madstodolist.dto;

import madstodolist.config.Mensajes;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

// Un mes del calendario: semanas completas de lunes a domingo, con los días
// del final del mes anterior y del principio del siguiente para completarlas
public class CalendarioMes {

    private final YearMonth mes;
    private final Locale idioma;
    private final List<List<DiaCalendario>> semanas = new ArrayList<>();
    private final List<BarrasSemana> semanasBarras = new ArrayList<>();

    // En español
    public CalendarioMes(YearMonth mes, LocalDate hoy, List<TareaData> tareas) {
        this(mes, hoy, tareas, new Locale("es"));
    }

    // idioma: el de la página, para el nombre del mes
    public CalendarioMes(YearMonth mes, LocalDate hoy, List<TareaData> tareas, Locale idioma) {
        this.mes = mes;
        this.idioma = idioma;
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
            semanasBarras.add(barrasDeLaSemana(lunes, tareas));
        }
    }

    // Una barra por cada tarea que ocupa algún día de la semana que empieza en ese lunes
    private static LocalDate primerDia(TareaData tarea) {
        return tarea.getFechaInicio() != null ? tarea.getFechaInicio() : tarea.getFechaFin();
    }

    private static LocalDate ultimoDia(TareaData tarea) {
        return tarea.getFechaFin() != null ? tarea.getFechaFin() : tarea.getFechaInicio();
    }

    private static BarrasSemana barrasDeLaSemana(LocalDate lunes, List<TareaData> tareas) {
        List<BarraCalendario> barras = new ArrayList<>();
        for (TareaData tarea : tareas) {
            if (tarea.seSolapaCon(lunes, lunes.plusDays(6))) {
                LocalDate inicio = primerDia(tarea);
                LocalDate fin = ultimoDia(tarea);
                // Lo que se sale de la semana se corta en el lunes o en el domingo
                LocalDate domingo = lunes.plusDays(6);
                boolean continuaAntes = inicio.isBefore(lunes);
                boolean continuaDespues = fin.isAfter(domingo);
                LocalDate desde = continuaAntes ? lunes : inicio;
                LocalDate hasta = continuaDespues ? domingo : fin;
                int dias = (int) ChronoUnit.DAYS.between(desde, hasta) + 1;
                barras.add(new BarraCalendario(tarea, desde.getDayOfWeek().getValue(), dias,
                        continuaAntes, continuaDespues));
            }
        }
        // Primero las que empiezan antes y, si empiezan el mismo día, las más largas, para que
        // ocupen los carriles de arriba y las cortas rellenen los huecos de debajo
        // Como Google Calendar: primero la tarea que empezó antes, aunque fuera en otra semana, y
        // entre las que empiezan el mismo día, la que dura más en total. Así, las que pasan de una
        // semana a otra siguen en el mismo orden
        barras.sort(Comparator.comparing((BarraCalendario barra) -> primerDia(barra.getTarea()))
                .thenComparing(barra -> ultimoDia(barra.getTarea()), Comparator.reverseOrder()));
        return new BarrasSemana(barras);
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

    // En el idioma de la página: «Diciembre de 2026» en español y «December 2026» en inglés
    public String getTitulo() {
        String nombre = mes.getMonth().getDisplayName(TextStyle.FULL_STANDALONE, idioma);
        nombre = Character.toUpperCase(nombre.charAt(0)) + nombre.substring(1);
        // El año como texto, para que no salga «2.026»
        return Mensajes.enIdioma(idioma, "calendario.mesYAnyo", nombre, String.valueOf(mes.getYear()));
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

    // Las barras de cada semana, en el mismo orden que getSemanas()
    public List<BarrasSemana> getSemanasBarras() {
        return semanasBarras;
    }
}
