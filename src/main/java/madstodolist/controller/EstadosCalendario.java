package madstodolist.controller;

import madstodolist.model.EstadoTareaEnum;

import java.util.ArrayList;
import java.util.List;

// Los filtros del calendario: los estados por los que se filtra (todos menos Descartada, porque
// las tareas descartadas no salen en él) y la parte de la URL que los lleva de un mes a otro
final class EstadosCalendario {

    static final List<EstadoTareaEnum> VISIBLES =
            List.of(EstadoTareaEnum.TODO, EstadoTareaEnum.IN_PROGRESS, EstadoTareaEnum.DONE);

    private EstadosCalendario() {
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
