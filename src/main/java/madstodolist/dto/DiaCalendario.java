package madstodolist.dto;

import java.time.LocalDate;

// Un día de la cuadrícula del calendario
public class DiaCalendario {

    private final LocalDate fecha;
    // false en los días del mes anterior o del siguiente que completan las semanas
    private final boolean delMes;
    private final boolean hoy;

    public DiaCalendario(LocalDate fecha, boolean delMes, boolean hoy) {
        this.fecha = fecha;
        this.delMes = delMes;
        this.hoy = hoy;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public boolean isDelMes() {
        return delMes;
    }

    public boolean isHoy() {
        return hoy;
    }
}
