package madstodolist.dto;

import java.util.List;

// Las barras de las tareas de una semana del calendario
public class BarrasSemana {

    private final List<BarraCalendario> barras;

    public BarrasSemana(List<BarraCalendario> barras) {
        this.barras = barras;
    }

    public List<BarraCalendario> getBarras() {
        return barras;
    }
}
