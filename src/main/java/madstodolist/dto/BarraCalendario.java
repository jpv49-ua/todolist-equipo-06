package madstodolist.dto;

// Una tarea dibujada en una semana del calendario: una barra que empieza en una columna
// (1 el lunes, 7 el domingo) y ocupa varios días
public class BarraCalendario {

    private final TareaData tarea;
    private final int columna;
    private final int dias;

    public BarraCalendario(TareaData tarea, int columna, int dias) {
        this.tarea = tarea;
        this.columna = columna;
        this.dias = dias;
    }

    public TareaData getTarea() {
        return tarea;
    }

    public int getColumna() {
        return columna;
    }

    public int getDias() {
        return dias;
    }
}
