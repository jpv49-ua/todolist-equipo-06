package madstodolist.dto;

// Una tarea dibujada en una semana del calendario: una barra que empieza en una columna
// (1 el lunes, 7 el domingo) y ocupa varios días. Si la tarea empieza antes de la semana
// o acaba después, la barra se corta en el borde y lo indica (continuaAntes / continuaDespues).
// carril: la fila de la semana en la que va (1 la primera), para no montarse sobre otra barra.
public class BarraCalendario {

    private final TareaData tarea;
    private final int columna;
    private final int dias;
    private final boolean continuaAntes;
    private final boolean continuaDespues;
    private int carril = 1;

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

    // Última columna que ocupa la barra
    public int getUltimaColumna() {
        return columna + dias - 1;
    }

    // Si comparte algún día de la semana con otra barra
    public boolean coincideCon(BarraCalendario otra) {
        return columna <= otra.getUltimaColumna() && otra.getColumna() <= getUltimaColumna();
    }

    public int getCarril() {
        return carril;
    }

    void setCarril(int carril) {
        this.carril = carril;
    }
}
