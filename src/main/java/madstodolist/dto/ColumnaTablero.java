package madstodolist.dto;

import madstodolist.model.EstadoTareaEnum;

import java.util.List;

// Una columna del tablero del equipo: las tareas que están en un estado
public class ColumnaTablero {

    private final EstadoTareaEnum estado;
    private final List<TareaData> tareas;

    public ColumnaTablero(EstadoTareaEnum estado, List<TareaData> tareas) {
        this.estado = estado;
        this.tareas = tareas;
    }

    public EstadoTareaEnum getEstado() {
        return estado;
    }

    public String getNombre() {
        return estado.getDescripcion();
    }

    public List<TareaData> getTareas() {
        return tareas;
    }

    // «En progreso: 3 tareas», para la etiqueta accesible de la columna
    public String getResumen() {
        int n = tareas.size();
        return getNombre() + ": " + n + (n == 1 ? " tarea" : " tareas");
    }
}
