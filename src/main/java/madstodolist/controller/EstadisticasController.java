package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.dto.UsuarioData;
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
    ManagerUserSession managerUserSession;

    // Como en TareaController: solo el propio usuario (401 si no es él o no hay nadie logeado)
    private void comprobarUsuarioLogeado(Long idUsuario) {
        Long idUsuarioLogeado = managerUserSession.usuarioLogeado();
        if (!idUsuario.equals(idUsuarioLogeado))
            throw new UsuarioNoLogeadoException();
    }

    // Una barra con las tareas personales del usuario (no las de sus equipos)
    @GetMapping("/usuarios/{id}/estadisticas")
    public String estadisticasUsuario(@PathVariable(value="id") Long idUsuario, Model model) {
        comprobarUsuarioLogeado(idUsuario);

        UsuarioData usuario = usuarioService.findById(idUsuario);
        model.addAttribute("usuario", usuario);
        model.addAttribute("estadisticas", tareaService.estadisticasUsuario(idUsuario));
        return "estadisticasUsuario";
    }
}
