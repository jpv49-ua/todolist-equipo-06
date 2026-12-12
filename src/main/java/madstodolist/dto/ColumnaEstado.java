package madstodolist.dto;

import madstodolist.config.Mensajes;
import madstodolist.config.WebConfig;
import madstodolist.model.EstadoTareaEnum;

import java.util.List;
import java.util.Locale;

// Una columna de la vista de estados del equipo: las tareas que están en un estado
public class ColumnaEstado {

    private final EstadoTareaEnum estado;
    private final List<TareaData> tareas;
    // Idioma de sus textos (el nombre del estado y el resumen)
    private final Locale idioma;

    public ColumnaEstado(EstadoTareaEnum estado, List<TareaData> tareas) {
        this(estado, tareas, WebConfig.IDIOMA_POR_DEFECTO);
    }

    public ColumnaEstado(EstadoTareaEnum estado, List<TareaData> tareas, Locale idioma) {
        this.estado = estado;
        this.tareas = tareas;
        this.idioma = idioma;
    }

    public EstadoTareaEnum getEstado() {
        return estado;
    }

    public String getNombre() {
        return Mensajes.enIdioma(idioma, "enum.EstadoTareaEnum." + estado.name());
    }

    public List<TareaData> getTareas() {
        return tareas;
    }

    // «En progreso: 3 tareas», para la etiqueta accesible de la columna
    public String getResumen() {
        return Columnas.resumen(idioma, getNombre(), tareas.size());
    }
}
