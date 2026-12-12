package madstodolist.controller;

import madstodolist.dto.TareaData;
import madstodolist.service.Textos;

import java.util.ArrayList;

// «Duplicar» una tarea: rellena el formulario de nueva tarea con los datos de otra, con el título
// «Copia de …». Copia título, descripción, prioridad, categorías, fechas y recurrencia y, en una tarea
// de equipo, sus responsables y su hito. No copia el estado, la estrella, la autoría ni nada de GitHub:
// al guardar el formulario se crea como cualquier tarea nueva
final class CopiaTarea {

    static final String PREFIJO = "Copia de ";

    private CopiaTarea() {}

    static void rellena(TareaData formulario, TareaData original) {
        String titulo = PREFIJO + original.getTitulo();
        formulario.setTitulo(titulo.length() > Textos.MAX_NOMBRE ? titulo.substring(0, Textos.MAX_NOMBRE) : titulo);
        formulario.setDescripcion(original.getDescripcion());
        formulario.setPrioridad(original.getPrioridad());
        formulario.setCategoriaIds(new ArrayList<>(original.getCategoriaIds()));
        formulario.setFechaInicio(original.getFechaInicio());
        formulario.setFechaFin(original.getFechaFin());
        formulario.setRecurrencia(original.getRecurrencia());
        if (original.getEquipoId() != null) {
            formulario.setResponsableIds(new ArrayList<>(original.getResponsableIds()));
            formulario.setHitoId(original.getHitoId());
        }
    }
}
