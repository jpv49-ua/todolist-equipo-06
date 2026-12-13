package madstodolist.model;

import java.time.LocalDate;

// Cada cuánto se repite una tarea recurrente. Al completarla se crea la siguiente
// repetición, con sus fechas avanzadas un periodo (siguiente).
public enum RecurrenciaTareaEnum {
    DIARIA("Diaria"),
    SEMANAL("Semanal"),
    MENSUAL("Mensual");

    private final String descripcion;

    RecurrenciaTareaEnum(String descripcion) {
        this.descripcion = descripcion;
    }

    public String getDescripcion() {
        return descripcion;
    }

    // La fecha un periodo después. Un mes después de un día que no existe en el mes siguiente
    // es el último día de ese mes: el 31 de enero pasa al 28 (o 29) de febrero.
    public LocalDate siguiente(LocalDate fecha) {
        switch (this) {
            case DIARIA:
                return fecha.plusDays(1);
            case SEMANAL:
                return fecha.plusWeeks(1);
            default:
                return fecha.plusMonths(1);
        }
    }
}
