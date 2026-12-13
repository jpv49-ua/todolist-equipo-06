package madstodolist.dto;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

// Un día de la cuadrícula del calendario
public class DiaCalendario {

    private final LocalDate fecha;
    // false en los días del mes anterior o del siguiente que completan las semanas
    private final boolean delMes;
    private final boolean hoy;
    // Tareas que ocupan este día (entre su fecha de inicio y la de fin)
    private final List<TareaData> tareas;

    public DiaCalendario(LocalDate fecha, boolean delMes, boolean hoy, List<TareaData> tareas) {
        this.fecha = fecha;
        this.delMes = delMes;
        this.hoy = hoy;
        this.tareas = tareas;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    // «Jueves, 10 de diciembre»: el encabezado de cada día en la vista Agenda
    public String getNombreLargo() {
        String nombre = fecha.format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", new Locale("es", "ES")));
        return Character.toUpperCase(nombre.charAt(0)) + nombre.substring(1);
    }

    public boolean isDelMes() {
        return delMes;
    }

    public boolean isHoy() {
        return hoy;
    }

    public List<TareaData> getTareas() {
        return tareas;
    }
}
