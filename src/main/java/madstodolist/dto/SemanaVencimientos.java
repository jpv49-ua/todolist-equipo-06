package madstodolist.dto;

import java.time.LocalDate;

// Una semana (de lunes a domingo) de la gráfica de vencimientos: cuántas pendientes acaban en ella
public class SemanaVencimientos {

    private final LocalDate lunes;
    private final int tareas;
    private final int maximo;

    public SemanaVencimientos(LocalDate lunes, int tareas, int maximo) {
        this.lunes = lunes;
        this.tareas = tareas;
        this.maximo = maximo;
    }

    public LocalDate getLunes() { return lunes; }

    public String getEtiqueta() { return Graficas.etiqueta(lunes); }

    public int getTareas() { return tareas; }

    // Relativo a la semana con más tareas
    public double getAncho() { return Graficas.ancho(tareas, maximo); }
}
