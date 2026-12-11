package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.config.Mensajes;
import madstodolist.controller.exception.EquipoNotFoundException;
import madstodolist.controller.exception.HitoNotFoundException;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.controller.exception.UsuarioNoMiembroEquipoException;
import madstodolist.dto.EquipoData;
import madstodolist.dto.HitoData;
import madstodolist.dto.UsuarioData;
import madstodolist.service.EquipoService;
import madstodolist.service.EquipoServiceException;
import madstodolist.service.HitoService;
import madstodolist.service.HitoServiceException;
import madstodolist.service.UsuarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

// Pestaña «Hitos» del equipo (como los milestones de GitHub): cualquier miembro los crea,
// edita, cierra o reabre y borra. Al borrar un hito sus tareas se quedan sin hito.
@Controller
public class HitoController {

    @Autowired
    HitoService hitoService;

    @Autowired
    EquipoService equipoService;

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    ManagerUserSession managerUserSession;

    @Autowired
    Mensajes mensajes;

    // Comprueba que hay un usuario logeado (401 si no), que el equipo existe (404 si no) y que
    // es miembro (401 si no), y devuelve el equipo
    private EquipoData comprobarMiembro(Long idEquipo, Model model) {
        Long idUsuario = managerUserSession.usuarioLogeado();
        UsuarioData usuario = idUsuario == null ? null : usuarioService.findById(idUsuario);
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
        if (model != null) {
            model.addAttribute("usuario", usuario);
            model.addAttribute("logeado", true);
            model.addAttribute("equipo", equipo);
        }
        return equipo;
    }

    // El hito, si es de ese equipo (404 si no existe o es de otro)
    private HitoData comprobarHitoDeEquipo(Long idEquipo, Long idHito) {
        try {
            HitoData hito = hitoService.findById(idHito);
            if (idEquipo.equals(hito.getEquipoId())) {
                return hito;
            }
        } catch (HitoServiceException e) {
            // Igual que si es de otro equipo
        }
        throw new HitoNotFoundException();
    }

    private static String volver(Long idEquipo) {
        return "redirect:/equipos/" + idEquipo + "/hitos";
    }

    @GetMapping("/equipos/{id}/hitos")
    public String hitosEquipo(@PathVariable("id") Long idEquipo, Model model) {
        comprobarMiembro(idEquipo, model);
        model.addAttribute("hitos", hitoService.hitosEquipo(idEquipo));
        return "hitosEquipo";
    }

    @PostMapping("/equipos/{id}/hitos/nuevo")
    public String nuevoHito(@PathVariable("id") Long idEquipo,
                            @RequestParam(required = false) String nombre,
                            @RequestParam(required = false) String descripcion,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaLimite,
                            RedirectAttributes flash) {
        comprobarMiembro(idEquipo, null);
        try {
            HitoData hito = hitoService.nuevoHito(idEquipo, nombre, descripcion, fechaLimite);
            flash.addFlashAttribute("mensaje", mensajes.texto("hitos.aviso.creado", hito.getNombre()));
        } catch (HitoServiceException e) {
            flash.addFlashAttribute("error", mensajes.error(e));
        }
        return volver(idEquipo);
    }

    @GetMapping("/equipos/{id}/hitos/{idHito}/editar")
    public String formEditarHito(@PathVariable("id") Long idEquipo, @PathVariable("idHito") Long idHito, Model model) {
        comprobarMiembro(idEquipo, model);
        model.addAttribute("hito", comprobarHitoDeEquipo(idEquipo, idHito));
        return "formEditarHito";
    }

    @PostMapping("/equipos/{id}/hitos/{idHito}/editar")
    public String editarHito(@PathVariable("id") Long idEquipo, @PathVariable("idHito") Long idHito,
                             @RequestParam(required = false) String nombre,
                             @RequestParam(required = false) String descripcion,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fechaLimite,
                             RedirectAttributes flash) {
        comprobarMiembro(idEquipo, null);
        comprobarHitoDeEquipo(idEquipo, idHito);
        try {
            hitoService.modificaHito(idHito, nombre, descripcion, fechaLimite);
            flash.addFlashAttribute("mensaje", mensajes.texto("hitos.aviso.modificado"));
        } catch (HitoServiceException e) {
            flash.addFlashAttribute("error", mensajes.error(e));
            return "redirect:/equipos/" + idEquipo + "/hitos/" + idHito + "/editar";
        }
        return volver(idEquipo);
    }

    // Cierra (cerrado=true) o vuelve a abrir un hito
    @PostMapping("/equipos/{id}/hitos/{idHito}/cerrado")
    public String cambiaCerrado(@PathVariable("id") Long idEquipo, @PathVariable("idHito") Long idHito,
                                @RequestParam boolean cerrado, RedirectAttributes flash) {
        comprobarMiembro(idEquipo, null);
        HitoData hito = comprobarHitoDeEquipo(idEquipo, idHito);
        hitoService.cambiaCerrado(idHito, cerrado);
        flash.addFlashAttribute("mensaje", mensajes.texto(cerrado ? "hitos.aviso.cerrado" : "hitos.aviso.reabierto",
                hito.getNombre()));
        return volver(idEquipo);
    }

    @PostMapping("/equipos/{id}/hitos/{idHito}/borrar")
    public String borrarHito(@PathVariable("id") Long idEquipo, @PathVariable("idHito") Long idHito,
                             RedirectAttributes flash) {
        comprobarMiembro(idEquipo, null);
        HitoData hito = comprobarHitoDeEquipo(idEquipo, idHito);
        hitoService.borraHito(idHito);
        flash.addFlashAttribute("mensaje", mensajes.texto("hitos.aviso.borrado", hito.getNombre()));
        return volver(idEquipo);
    }
}
