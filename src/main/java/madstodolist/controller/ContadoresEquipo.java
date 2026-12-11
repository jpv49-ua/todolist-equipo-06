package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.service.EquipoService;
import madstodolist.service.HitoService;
import madstodolist.service.SolicitudEquipoService;
import madstodolist.service.TareaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

// Números de las pestañas del equipo (fragments :: pestanasEquipo los pide como @contadoresEquipo),
// para que cada vista no tenga que pasarlos en su modelo
@Component("contadoresEquipo")
public class ContadoresEquipo {

    @Autowired
    private EquipoService equipoService;
    @Autowired
    private TareaService tareaService;
    @Autowired
    private HitoService hitoService;
    @Autowired
    private SolicitudEquipoService solicitudEquipoService;
    @Autowired
    private ManagerUserSession managerUserSession;

    public int miembros(Long idEquipo) {
        return equipoService.usuariosEquipo(idEquipo).size();
    }

    // Tareas que quedan por hacer: ni hechas ni descartadas
    public long pendientes(Long idEquipo) {
        return tareaService.allTareasEquipo(idEquipo).stream()
                .filter(t -> t.getEstado() != EstadoTareaEnum.DONE && t.getEstado() != EstadoTareaEnum.DESCARTADA)
                .count();
    }

    public int hitosAbiertos(Long idEquipo) {
        return hitoService.hitosAbiertosEquipo(idEquipo).size();
    }

    // Solicitudes para entrar en el equipo, solo si el usuario logeado es su líder (las decide él)
    public int solicitudesParaElLider(Long idEquipo) {
        Long usuario = managerUserSession.usuarioLogeado();
        if (usuario == null || !equipoService.esAdministradorDeEquipo(idEquipo, usuario)) {
            return 0;
        }
        return solicitudEquipoService.solicitudesPendientes(idEquipo).size();
    }
}
