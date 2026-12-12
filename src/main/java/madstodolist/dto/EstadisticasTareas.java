package madstodolist.dto;

import madstodolist.model.EstadoTareaEnum;

import java.util.Collection;

// Cuántas tareas están pendientes (por hacer y en progreso), hechas y descartadas.
// Las descartadas no cuentan en el total ni en el porcentaje: no son trabajo de nadie.
public class EstadisticasTareas {

    private final int pendientes;
    private final int hechas;
    private final int descartadas;

    public EstadisticasTareas(int pendientes, int hechas, int descartadas) {
        this.pendientes = pendientes;
        this.hechas = hechas;
        this.descartadas = descartadas;
    }

    // Cuenta las tareas por su estado. Una tarea sin estado cuenta como pendiente.
    public static EstadisticasTareas de(Collection<TareaData> tareas) {
        int pendientes = 0;
        int hechas = 0;
        int descartadas = 0;
        for (TareaData tarea : tareas) {
            if (tarea.getEstado() == EstadoTareaEnum.DONE) {
                hechas++;
            } else if (tarea.getEstado() == EstadoTareaEnum.DESCARTADA) {
                descartadas++;
            } else {
                pendientes++;
            }
        }
        return new EstadisticasTareas(pendientes, hechas, descartadas);
    }

    public int getPendientes() {
        return pendientes;
    }

    public int getHechas() {
        return hechas;
    }

    public int getDescartadas() {
        return descartadas;
    }

    // Pendientes más hechas: las descartadas no cuentan
    public int getTotalContado() {
        return pendientes + hechas;
    }

    // Hechas entre pendientes más hechas, redondeado a entero (0 si no hay ninguna)
    public int getPorcentajeHechas() {
        if (isVacia()) {
            return 0;
        }
        return (int) Math.round(100.0 * hechas / getTotalContado());
    }

    // El resto hasta 100, para que las dos partes de la barra sumen siempre 100
    // (0 si no hay ninguna)
    public int getPorcentajePendientes() {
        return isVacia() ? 0 : 100 - getPorcentajeHechas();
    }

    // Sin tareas pendientes ni hechas: no hay barra que pintar
    public boolean isVacia() {
        return getTotalContado() == 0;
    }
}
