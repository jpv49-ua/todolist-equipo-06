package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.controller.exception.EquipoNotFoundException;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.controller.exception.UsuarioNoMiembroEquipoException;
import madstodolist.dto.EquipoData;
import madstodolist.dto.UsuarioData;
import madstodolist.service.EquipoService;
import madstodolist.service.EquipoServiceException;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

// Estadísticas de tareas pendientes y hechas: las personales de un usuario y las de un equipo.
// Las barras se pintan en el servidor (Bootstrap .progress-stacked), sin JavaScript.
@Controller
public class EstadisticasController {

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    TareaService tareaService;

    @Autowired
    EquipoService equipoService;

    @Autowired
    ManagerUserSession managerUserSession;

    // Como en TareaController: solo el propio usuario (401 si no es él o no hay nadie logeado)
    private void comprobarUsuarioLogeado(Long idUsuario) {
        Long idUsuarioLogeado = managerUserSession.usuarioLogeado();
        if (!idUsuario.equals(idUsuarioLogeado))
            throw new UsuarioNoLogeadoException();
    }

    // Como en EquipoController y HitoController: hay un usuario logeado (401 si no), el equipo existe
    // (404 si no) y el usuario es miembro (401 si no). Devuelve el equipo.
    private EquipoData comprobarMiembroDeEquipo(Long idEquipo, UsuarioData usuario) {
        if (usuario == null) {
            throw new UsuarioNoLogeadoException();
        }
        EquipoData equipo;
        try {
            equipo = equipoService.recuperarEquipo(idEquipo);
        } catch (EquipoServiceException e) {
            throw new EquipoNotFoundException();
        }
        if (!equipoService.esMiembroDeEquipo(idEquipo, usuario.getId())) {
            throw new UsuarioNoMiembroEquipoException();
        }
        return equipo;
    }

    // Una barra con las tareas personales del usuario (no las de sus equipos)
    @GetMapping("/usuarios/{id}/estadisticas")
    public String estadisticasUsuario(@PathVariable(value="id") Long idUsuario, Model model) {
        comprobarUsuarioLogeado(idUsuario);

        UsuarioData usuario = usuarioService.findById(idUsuario);
        model.addAttribute("usuario", usuario);
        model.addAttribute("estadisticas", tareaService.estadisticasUsuario(idUsuario));
        model.addAttribute("graficas", tareaService.graficasUsuario(idUsuario));
        return "estadisticasUsuario";
    }

    // Pestaña Estadísticas del equipo: la barra de todo el equipo, una por miembro (primero el usuario
    // logeado y después por nombre, como en la ficha del equipo) y «Sin asignar». Solo para miembros.
    @GetMapping("/equipos/{id}/estadisticas")
    public String estadisticasEquipo(@PathVariable(value="id") Long idEquipo, Model model) {
        Long idUsuarioLogeado = managerUserSession.usuarioLogeado();
        UsuarioData usuario = idUsuarioLogeado == null ? null : usuarioService.findById(idUsuarioLogeado);
        EquipoData equipo = comprobarMiembroDeEquipo(idEquipo, usuario);

        model.addAttribute("usuario", usuario);
        model.addAttribute("logeado", true);
        model.addAttribute("equipo", equipo);
        model.addAttribute("estadisticas", tareaService.estadisticasEquipo(idEquipo, usuario.getId()));
        model.addAttribute("graficas", tareaService.graficasEquipo(idEquipo, usuario.getId()));
        return "estadisticasEquipo";
    }
}
