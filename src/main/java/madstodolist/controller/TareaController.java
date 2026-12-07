package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.authentication.PapeleraTareas;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.controller.exception.TareaNotFoundException;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.model.PrioridadTareaEnum;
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
import java.util.Optional;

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

    @Autowired
    PapeleraTareas papeleraTareas;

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
        model.addAttribute("prioridades", PrioridadTareaEnum.values());
        // Una tarea nueva tiene prioridad MEDIA salvo que se elija otra
        if (tareaData.getPrioridad() == null) {
            tareaData.setPrioridad(PrioridadTareaEnum.MEDIA);
        }
        return "formNuevaTarea";
    }

    @PostMapping("/usuarios/{id}/tareas/nueva")
    public String nuevaTarea(@PathVariable(value="id") Long idUsuario, @ModelAttribute TareaData tareaData,
                             Model model, RedirectAttributes flash,
                             HttpSession session) {

        comprobarUsuarioLogeado(idUsuario);

        // Las fechas se comprueban antes de crear la tarea, para no crearla a medias.
        // Si no valen, se vuelve al formulario con el error y con lo que se había escrito.
        try {
            tareaService.compruebaFechas(tareaData.getFechaInicio(), tareaData.getFechaFin());
        } catch (TareaServiceException e) {
            model.addAttribute("error", e.getMessage());
            return formNuevaTarea(idUsuario, tareaData, model, session);
        }

        TareaData nueva = tareaService.nuevaTareaUsuario(idUsuario, tareaData.getTitulo());
        if (tareaData.getCategoriaId() != null) {
            tareaService.asignaCategoria(nueva.getId(), tareaData.getCategoriaId());
        }
        if (tareaData.getPrioridad() != null) {
            tareaService.asignaPrioridad(nueva.getId(), tareaData.getPrioridad());
        }
        tareaService.asignaFechas(nueva.getId(), tareaData.getFechaInicio(), tareaData.getFechaFin());
        tareaService.asignaDescripcion(nueva.getId(), tareaData.getDescripcion());
        flash.addFlashAttribute("mensaje", "Tarea creada correctamente");
        return "redirect:/usuarios/" + idUsuario + "/tareas";
     }

    @GetMapping("/usuarios/{id}/tareas")
    public String listadoTareas(@PathVariable(value="id") Long idUsuario,
                                @RequestParam(value="categoria", required=false) Long idCategoria,
                                @RequestParam(value="destacadas", defaultValue="false") boolean soloDestacadas,
                                @RequestParam(value="completadas", defaultValue="false") boolean verCompletadas,
                                @RequestParam(value="estado", required=false) EstadoTareaEnum estado,
                                @RequestParam(value="orden", required=false) String orden,
                                Model model, HttpSession session) {

        comprobarUsuarioLogeado(idUsuario);

        UsuarioData usuario = usuarioService.findById(idUsuario);
        String ordenSeleccionado = OrdenTareas.elige(orden, session);
        List<TareaData> tareas = OrdenTareas.aplica(
                tareaService.allTareasUsuario(idUsuario, idCategoria, soloDestacadas, verCompletadas, estado),
                ordenSeleccionado);
        model.addAttribute("ordenSeleccionado", ordenSeleccionado);
        model.addAttribute("usuario", usuario);
        model.addAttribute("tareas", tareas);
        model.addAttribute("categorias", categoriaService.allCategoriasUsuario(idUsuario));
        model.addAttribute("categoriaSeleccionada", idCategoria);
        model.addAttribute("soloDestacadas", soloDestacadas);
        model.addAttribute("verCompletadas", verCompletadas);
        model.addAttribute("estadoSeleccionado", estado);
        // Si hay tareas personales borradas, se pueden recuperar con Deshacer o Ctrl+Z
        model.addAttribute("hayTareasBorradas", papeleraTareas.hayPersonal(idUsuario));
        model.addAttribute("estados", EstadoTareaEnum.values());
        return "listaTareas";
    }

    // Datos que necesita el formulario de edición de una tarea personal, además de tareaData
    private void preparaFormEditarTarea(TareaData tarea, Model model) {
        model.addAttribute("usuario", usuarioService.findById(tarea.getUsuarioId()));
        model.addAttribute("tarea", tarea);
        model.addAttribute("categorias", categoriaService.allCategoriasUsuario(tarea.getUsuarioId()));
        model.addAttribute("prioridades", PrioridadTareaEnum.values());
    }

    @GetMapping("/tareas/{id}/editar")
    public String formEditaTarea(@PathVariable(value="id") Long idTarea, @ModelAttribute TareaData tareaData,
                                 Model model, HttpSession session) {

        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        comprobarUsuarioLogeado(tarea.getUsuarioId());

        preparaFormEditarTarea(tarea, model);
        tareaData.setTitulo(tarea.getTitulo());
        tareaData.setCategoriaId(tarea.getCategoriaId());
        tareaData.setPrioridad(tarea.getPrioridad());
        tareaData.setFechaInicio(tarea.getFechaInicio());
        tareaData.setFechaFin(tarea.getFechaFin());
        tareaData.setDescripcion(tarea.getDescripcion());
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

        // Las fechas se comprueban antes de tocar la tarea, para no dejarla a medias.
        // Si no valen, se vuelve al formulario con el error y con lo que se había escrito.
        try {
            tareaService.compruebaFechas(tareaData.getFechaInicio(), tareaData.getFechaFin());
        } catch (TareaServiceException e) {
            model.addAttribute("error", e.getMessage());
            preparaFormEditarTarea(tarea, model);
            return "formEditarTarea";
        }

        tareaService.modificaTarea(idTarea, tareaData.getTitulo());
        tareaService.asignaCategoria(idTarea, tareaData.getCategoriaId());
        if (tareaData.getPrioridad() != null) {
            tareaService.asignaPrioridad(idTarea, tareaData.getPrioridad());
        }
        tareaService.asignaFechas(idTarea, tareaData.getFechaInicio(), tareaData.getFechaFin());
        tareaService.asignaDescripcion(idTarea, tareaData.getDescripcion());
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
        tareaData.setDescripcion(tarea.getDescripcion());
        return "detalleTarea";
    }

    @PostMapping("/tareas/{id}/descripcion")
    public String guardaDescripcion(@PathVariable(value="id") Long idTarea, @ModelAttribute TareaData tareaData,
                                   RedirectAttributes flash, HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        comprobarUsuarioLogeado(tarea.getUsuarioId());

        try {
            tareaService.guardaDescripcion(idTarea, tareaData.getDescripcion());
        } catch (TareaServiceException e) {
            // Si la descripción no es válida, volvemos al formulario mostrando el error
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/tareas/" + idTarea;
        }
        flash.addFlashAttribute("mensaje", "Descripción guardada correctamente");
        return "redirect:/usuarios/" + tarea.getUsuarioId() + "/tareas";
    }

    @DeleteMapping("/tareas/{id}/descripcion")
    @ResponseBody
    public String borrarDescripcion(@PathVariable(value="id") Long idTarea, HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        comprobarUsuarioLogeado(tarea.getUsuarioId());

        tareaService.borraDescripcion(idTarea);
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

        papeleraTareas.guarda(tareaService.borraTarea(idTarea));
        return "";
    }

    // Borra la tarea desde el listado y vuelve a él, con los mismos filtros, mostrando el
    // aviso para deshacer el borrado. La copia de la tarea queda en la papelera de la sesión.
    @PostMapping("/tareas/{id}/borrar")
    public String borrarTareaDesdeListado(@PathVariable(value="id") Long idTarea,
                                          @RequestParam(value="categoria", required=false) Long idCategoria,
                                          @RequestParam(value="destacadas", defaultValue="false") boolean soloDestacadas,
                                          @RequestParam(value="completadas", defaultValue="false") boolean verCompletadas,
                                          @RequestParam(value="filtroEstado", required=false) EstadoTareaEnum filtroEstado,
                                          RedirectAttributes redirect, HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        comprobarUsuarioLogeado(tarea.getUsuarioId());

        papeleraTareas.guarda(tareaService.borraTarea(idTarea));
        redirect.addFlashAttribute("tareaBorrada", tarea.getTitulo());
        añadeFiltros(redirect, idCategoria, soloDestacadas, verCompletadas, filtroEstado);
        return "redirect:/usuarios/" + tarea.getUsuarioId() + "/tareas";
    }

    // Deshace el último borrado de una tarea personal del usuario (botón Deshacer o Ctrl+Z / ⌘+Z)
    @PostMapping("/usuarios/{id}/tareas/deshacer-borrado")
    public String deshacerBorradoTarea(@PathVariable(value="id") Long idUsuario,
                                       @RequestParam(value="categoria", required=false) Long idCategoria,
                                       @RequestParam(value="destacadas", defaultValue="false") boolean soloDestacadas,
                                       @RequestParam(value="completadas", defaultValue="false") boolean verCompletadas,
                                       @RequestParam(value="filtroEstado", required=false) EstadoTareaEnum filtroEstado,
                                       RedirectAttributes redirect, HttpSession session) {
        comprobarUsuarioLogeado(idUsuario);

        Optional<TareaData> borrada = papeleraTareas.sacaUltimaPersonal(idUsuario);
        if (borrada.isEmpty()) {
            redirect.addFlashAttribute("error", "No hay ninguna tarea borrada que recuperar");
        } else {
            try {
                tareaService.restauraTarea(borrada.get());
                redirect.addFlashAttribute("mensaje", "Tarea «" + borrada.get().getTitulo() + "» recuperada");
            } catch (TareaServiceException e) {
                redirect.addFlashAttribute("error", "No se ha podido recuperar la tarea: " + e.getMessage());
            }
        }
        añadeFiltros(redirect, idCategoria, soloDestacadas, verCompletadas, filtroEstado);
        return "redirect:/usuarios/" + idUsuario + "/tareas";
    }

    // Cambia el estado de la tarea y vuelve al listado con los mismos filtros que tenía
    @PostMapping("/tareas/{id}/estado")
    public String cambiaEstadoTarea(@PathVariable(value="id") Long idTarea, @RequestParam EstadoTareaEnum estado,
                                    @RequestParam(value="categoria", required=false) Long idCategoria,
                                    @RequestParam(value="destacadas", defaultValue="false") boolean soloDestacadas,
                                    @RequestParam(value="completadas", defaultValue="false") boolean verCompletadas,
                                    @RequestParam(value="filtroEstado", required=false) EstadoTareaEnum filtroEstado,
                                    RedirectAttributes flash, HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        comprobarUsuarioLogeado(tarea.getUsuarioId());

        tareaService.cambiaEstadoTarea(idTarea, estado);
        flash.addFlashAttribute("mensaje", "Estado de la tarea modificado correctamente");
        añadeFiltros(flash, idCategoria, soloDestacadas, verCompletadas, filtroEstado);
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
                                       @RequestParam(value="filtroEstado", required=false) EstadoTareaEnum filtroEstado,
                                       RedirectAttributes redirect, HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        comprobarUsuarioLogeado(tarea.getUsuarioId());

        tareaService.cambiaDestacada(idTarea, destacada);
        añadeFiltros(redirect, idCategoria, soloDestacadas, verCompletadas, filtroEstado);
        return "redirect:/usuarios/" + tarea.getUsuarioId() + "/tareas";
    }

    // Añade a la redirección los filtros activos del listado, para volver a él tal como estaba.
    // El filtro de estado llega de los formularios como filtroEstado (para no chocar con el
    // estado nuevo de la tarea) y vuelve al listado como estado, que es como lo lee el listado.
    private void añadeFiltros(RedirectAttributes redirect, Long idCategoria, boolean soloDestacadas,
                              boolean verCompletadas, EstadoTareaEnum filtroEstado) {
        if (idCategoria != null) {
            redirect.addAttribute("categoria", idCategoria);
        }
        if (soloDestacadas) {
            redirect.addAttribute("destacadas", true);
        }
        if (verCompletadas) {
            redirect.addAttribute("completadas", true);
        }
        if (filtroEstado != null) {
            redirect.addAttribute("estado", filtroEstado);
        }
    }
}
