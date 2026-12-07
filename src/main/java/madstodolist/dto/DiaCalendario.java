package madstodolist.dto;

import java.time.LocalDate;

// Un día de la cuadrícula del calendario
public class DiaCalendario {

    private final LocalDate fecha;

    public DiaCalendario(LocalDate fecha) {
        this.fecha = fecha;
    }

    public LocalDate getFecha() {
        return fecha;
    }
}
