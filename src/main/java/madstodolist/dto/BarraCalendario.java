package madstodolist.dto;

// Una tarea dibujada en una semana del calendario: una barra que empieza en una columna
// (1 el lunes, 7 el domingo) y ocupa varios días. Si la tarea empieza antes de la semana
// o acaba después, la barra se corta en el borde y lo indica (continuaAntes / continuaDespues).
public class BarraCalendario {

    private final TareaData tarea;
    private final int columna;
    private final int dias;
    private final boolean continuaAntes;
    private final boolean continuaDespues;

    public BarraCalendario(TareaData tarea, int columna, int dias, boolean continuaAntes, boolean continuaDespues) {
        this.tarea = tarea;
        this.columna = columna;
        this.dias = dias;
        this.continuaAntes = continuaAntes;
        this.continuaDespues = continuaDespues;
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

    public boolean isContinuaAntes() {
        return continuaAntes;
    }

    public boolean isContinuaDespues() {
        return continuaDespues;
    }
}
