package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.controller.exception.TareaNotFoundException;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.service.CategoriaService;
import madstodolist.service.TareaService;
import madstodolist.service.TareaServiceException;
import madstodolist.service.UsuarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.servlet.http.HttpSession;
import java.util.List;

@Controller
public class TareaController {

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    TareaService tareaService;

    @Autowired
    CategoriaService categoriaService;

    @Autowired
    ManagerUserSession managerUserSession;

    private void comprobarUsuarioLogeado(Long idUsuario) {
        Long idUsuarioLogeado = managerUserSession.usuarioLogeado();
        if (!idUsuario.equals(idUsuarioLogeado))
            throw new UsuarioNoLogeadoException();
    }

    @GetMapping("/usuarios/{id}/tareas/nueva")
    public String formNuevaTarea(@PathVariable(value="id") Long idUsuario,
                                 @ModelAttribute TareaData tareaData, Model model,
                                 HttpSession session) {

        comprobarUsuarioLogeado(idUsuario);

        UsuarioData usuario = usuarioService.findById(idUsuario);
        model.addAttribute("usuario", usuario);
        model.addAttribute("categorias", categoriaService.allCategoriasUsuario(idUsuario));
        return "formNuevaTarea";
    }

    @PostMapping("/usuarios/{id}/tareas/nueva")
    public String nuevaTarea(@PathVariable(value="id") Long idUsuario, @ModelAttribute TareaData tareaData,
                             Model model, RedirectAttributes flash,
                             HttpSession session) {

        comprobarUsuarioLogeado(idUsuario);

        TareaData nueva = tareaService.nuevaTareaUsuario(idUsuario, tareaData.getTitulo());
        if (tareaData.getCategoriaId() != null) {
            tareaService.asignaCategoria(nueva.getId(), tareaData.getCategoriaId());
        }
        flash.addFlashAttribute("mensaje", "Tarea creada correctamente");
        return "redirect:/usuarios/" + idUsuario + "/tareas";
     }

    @GetMapping("/usuarios/{id}/tareas")
    public String listadoTareas(@PathVariable(value="id") Long idUsuario,
                                @RequestParam(value="categoria", required=false) Long idCategoria,
                                @RequestParam(value="destacadas", defaultValue="false") boolean soloDestacadas,
                                @RequestParam(value="completadas", defaultValue="false") boolean verCompletadas,
                                Model model, HttpSession session) {

        comprobarUsuarioLogeado(idUsuario);

        UsuarioData usuario = usuarioService.findById(idUsuario);
        List<TareaData> tareas = tareaService.allTareasUsuario(idUsuario, idCategoria, soloDestacadas, verCompletadas);
        model.addAttribute("usuario", usuario);
        model.addAttribute("tareas", tareas);
        model.addAttribute("categorias", categoriaService.allCategoriasUsuario(idUsuario));
        model.addAttribute("categoriaSeleccionada", idCategoria);
        model.addAttribute("soloDestacadas", soloDestacadas);
        model.addAttribute("verCompletadas", verCompletadas);
        model.addAttribute("estados", EstadoTareaEnum.values());
        return "listaTareas";
    }

    @GetMapping("/tareas/{id}/editar")
    public String formEditaTarea(@PathVariable(value="id") Long idTarea, @ModelAttribute TareaData tareaData,
                                 Model model, HttpSession session) {

        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        comprobarUsuarioLogeado(tarea.getUsuarioId());

        UsuarioData usuario = usuarioService.findById(tarea.getUsuarioId());
        model.addAttribute("usuario", usuario);
        model.addAttribute("tarea", tarea);
        model.addAttribute("categorias", categoriaService.allCategoriasUsuario(tarea.getUsuarioId()));
        tareaData.setTitulo(tarea.getTitulo());
        tareaData.setCategoriaId(tarea.getCategoriaId());
        return "formEditarTarea";
    }

    @PostMapping("/tareas/{id}/editar")
    public String grabaTareaModificada(@PathVariable(value="id") Long idTarea, @ModelAttribute TareaData tareaData,
                                       Model model, RedirectAttributes flash, HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        Long idUsuario = tarea.getUsuarioId();

        comprobarUsuarioLogeado(idUsuario);

        tareaService.modificaTarea(idTarea, tareaData.getTitulo());
        tareaService.asignaCategoria(idTarea, tareaData.getCategoriaId());
        flash.addFlashAttribute("mensaje", "Tarea modificada correctamente");
        return "redirect:/usuarios/" + tarea.getUsuarioId() + "/tareas";
    }

    @GetMapping("/tareas/{id}")
    public String detalleTarea(@PathVariable(value="id") Long idTarea, @ModelAttribute TareaData tareaData,
                               Model model, HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        comprobarUsuarioLogeado(tarea.getUsuarioId());

        UsuarioData usuario = usuarioService.findById(tarea.getUsuarioId());
        model.addAttribute("usuario", usuario);
        model.addAttribute("tarea", tarea);
        tareaData.setComentario(tarea.getComentario());
        return "detalleTarea";
    }

    @PostMapping("/tareas/{id}/comentario")
    public String guardaComentario(@PathVariable(value="id") Long idTarea, @ModelAttribute TareaData tareaData,
                                   RedirectAttributes flash, HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        comprobarUsuarioLogeado(tarea.getUsuarioId());

        try {
            tareaService.guardaComentario(idTarea, tareaData.getComentario());
        } catch (TareaServiceException e) {
            // Si el comentario no es válido, volvemos al formulario mostrando el error
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/tareas/" + idTarea;
        }
        flash.addFlashAttribute("mensaje", "Comentario guardado correctamente");
        return "redirect:/usuarios/" + tarea.getUsuarioId() + "/tareas";
    }

    @DeleteMapping("/tareas/{id}/comentario")
    @ResponseBody
    public String borrarComentario(@PathVariable(value="id") Long idTarea, HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        comprobarUsuarioLogeado(tarea.getUsuarioId());

        tareaService.borraComentario(idTarea);
        return "";
    }

    @DeleteMapping("/tareas/{id}")
    @ResponseBody
    // La anotación @ResponseBody sirve para que la cadena devuelta sea la resupuesta
    // de la petición HTTP, en lugar de una plantilla thymeleaf
    public String borrarTarea(@PathVariable(value="id") Long idTarea, RedirectAttributes flash, HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        comprobarUsuarioLogeado(tarea.getUsuarioId());

        tareaService.borraTarea(idTarea);
        return "";
    }

    // Cambia el estado de la tarea y vuelve al listado con los mismos filtros que tenía
    @PostMapping("/tareas/{id}/estado")
    public String cambiaEstadoTarea(@PathVariable(value="id") Long idTarea, @RequestParam EstadoTareaEnum estado,
                                    @RequestParam(value="categoria", required=false) Long idCategoria,
                                    @RequestParam(value="destacadas", defaultValue="false") boolean soloDestacadas,
                                    @RequestParam(value="completadas", defaultValue="false") boolean verCompletadas,
                                    RedirectAttributes flash, HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        comprobarUsuarioLogeado(tarea.getUsuarioId());

        tareaService.cambiaEstadoTarea(idTarea, estado);
        flash.addFlashAttribute("mensaje", "Estado de la tarea modificado correctamente");
        añadeFiltros(flash, idCategoria, soloDestacadas, verCompletadas);
        return "redirect:/usuarios/" + tarea.getUsuarioId() + "/tareas";
    }

    // Marca o desmarca la tarea como destacada (la estrella del listado). Vuelve al
    // listado con los mismos filtros que tenía (categoría, solo destacadas y completadas).
    @PostMapping("/tareas/{id}/destacada")
    public String cambiaDestacadaTarea(@PathVariable(value="id") Long idTarea,
                                       @RequestParam boolean destacada,
                                       @RequestParam(value="categoria", required=false) Long idCategoria,
                                       @RequestParam(value="destacadas", defaultValue="false") boolean soloDestacadas,
                                       @RequestParam(value="completadas", defaultValue="false") boolean verCompletadas,
                                       RedirectAttributes redirect, HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        comprobarUsuarioLogeado(tarea.getUsuarioId());

        tareaService.cambiaDestacada(idTarea, destacada);
        añadeFiltros(redirect, idCategoria, soloDestacadas, verCompletadas);
        return "redirect:/usuarios/" + tarea.getUsuarioId() + "/tareas";
    }

    // Añade a la redirección los filtros activos del listado, para volver a él tal como estaba
    private void añadeFiltros(RedirectAttributes redirect, Long idCategoria, boolean soloDestacadas,
                              boolean verCompletadas) {
        if (idCategoria != null) {
            redirect.addAttribute("categoria", idCategoria);
        }
        if (soloDestacadas) {
            redirect.addAttribute("destacadas", true);
        }
        if (verCompletadas) {
            redirect.addAttribute("completadas", true);
        }
    }
}
