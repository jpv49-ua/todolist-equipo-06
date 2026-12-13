package madstodolist.controller;

import madstodolist.dto.TareaData;
import madstodolist.model.EstadoTareaEnum;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

// Los filtros del calendario, como los del listado: por categoría y por estado. Da los estados
// por los que se filtra (todos menos Descartada, porque las tareas descartadas no salen en él),
// las tareas que pasan los filtros y la parte de la URL que los lleva de un mes a otro y a la lista
final class FiltrosCalendario {

    static final List<EstadoTareaEnum> ESTADOS =
            List.of(EstadoTareaEnum.TODO, EstadoTareaEnum.IN_PROGRESS, EstadoTareaEnum.DONE);

    private FiltrosCalendario() {
    }

    // Con estado, solo las tareas en ese estado; con categoría, solo las que la tienen; los dos a la vez
    static List<TareaData> aplica(List<TareaData> tareas, Long idCategoria, EstadoTareaEnum estado) {
        return tareas.stream()
                .filter(tarea -> estado == null || tarea.getEstado() == estado)
                .filter(tarea -> idCategoria == null
                        || tarea.getCategorias().stream().anyMatch(c -> idCategoria.equals(c.getId())))
                .collect(Collectors.toList());
    }

    // «categoria=3&estado=DONE», solo con los que haya; vacía si no hay ninguno
    static String query(Long idCategoria, EstadoTareaEnum estado) {
        List<String> partes = new ArrayList<>();
        if (idCategoria != null) {
            partes.add("categoria=" + idCategoria);
        }
        if (estado != null) {
            partes.add("estado=" + estado.name());
        }
        return String.join("&", partes);
    }
}
