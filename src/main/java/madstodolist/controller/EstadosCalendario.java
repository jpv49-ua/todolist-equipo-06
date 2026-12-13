package madstodolist.controller;

import madstodolist.model.EstadoTareaEnum;

import java.util.List;

// Los estados por los que se filtra el calendario: todos menos Descartada, porque las tareas
// descartadas no salen en él
final class EstadosCalendario {

    static final List<EstadoTareaEnum> VISIBLES =
            List.of(EstadoTareaEnum.TODO, EstadoTareaEnum.IN_PROGRESS, EstadoTareaEnum.DONE);

    private EstadosCalendario() {
    }
}
