package madstodolist.controller;

import madstodolist.dto.TareaData;
import madstodolist.service.TareaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.stream.Stream;

// Números de las tareas del usuario que salen en el menú y en Mis tareas (las plantillas los piden
// como @contadoresTareas), para que cada vista no tenga que pasarlos en su modelo
@Component("contadoresTareas")
public class ContadoresTareas {

    @Autowired
    private TareaService tareaService;

    // Pendientes que ya vencieron o vencen hoy: las personales y las de equipo asignadas al usuario.
    // Es el aviso de «Tareas» en el menú lateral y en la barra inferior.
    public long vencidasOParaHoy(Long idUsuario) {
        return Stream.concat(tareaService.allTareasUsuario(idUsuario).stream(),
                             tareaService.tareasDeEquipoAsignadas(idUsuario).stream())
                .filter(t -> t.isVencida() || t.isVenceHoy())
                .count();
    }

    // Tareas personales en cualquier estado: con 0, Mis tareas vacía invita a crear la primera
    public int total(Long idUsuario) {
        return tareaService.allTareasUsuario(idUsuario).size();
    }

    // Tareas personales vencidas: las que deja el filtro «Solo vencidas» de Mis tareas
    public long vencidasPersonales(Long idUsuario) {
        return tareaService.allTareasUsuario(idUsuario).stream().filter(TareaData::isVencida).count();
    }
}
