package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.authentication.PapeleraTareas;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.controller.exception.TareaNotFoundException;
import madstodolist.dto.CalendarioMes;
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
import org.springframework.web.util.UriComponentsBuilder;

import javax.servlet.http.HttpSession;
import java.time.LocalDate;
import java.time.YearMonth;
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
        flash.addFlashAttribute("mensaje", "Tarea creada correctamente");
        return "redirect:/usuarios/" + idUsuario + "/tareas";
     }

    @GetMapping("/usuarios/{id}/tareas")
    public String listadoTareas(@PathVariable(value="id") Long idUsuario,
                                @RequestParam(value="categoria", required=false) Long idCategoria,
                                @RequestParam(value="destacadas", defaultValue="false") boolean soloDestacadas,
                                @RequestParam(value="completadas", defaultValue="false") boolean verCompletadas,
                                @RequestParam(value="estado", required=false) EstadoTareaEnum estado,
                                @RequestParam(value="buscar", required=false) String buscar,
                                Model model, HttpSession session) {

        comprobarUsuarioLogeado(idUsuario);

        UsuarioData usuario = usuarioService.findById(idUsuario);
        List<TareaData> tareas = tareaService.allTareasUsuario(idUsuario, idCategoria, soloDestacadas, verCompletadas,
                estado, buscar);
        model.addAttribute("usuario", usuario);
        model.addAttribute("tareas", tareas);
        model.addAttribute("categorias", categoriaService.allCategoriasUsuario(idUsuario));
        model.addAttribute("categoriaSeleccionada", idCategoria);
        model.addAttribute("soloDestacadas", soloDestacadas);
        model.addAttribute("verCompletadas", verCompletadas);
        model.addAttribute("estadoSeleccionado", estado);
        model.addAttribute("buscar", buscar);
        model.addAttribute("urlQuitarBusqueda", urlListado("/usuarios/" + idUsuario + "/tareas",
                idCategoria, soloDestacadas, verCompletadas, estado));
        // Si hay tareas personales borradas, se pueden recuperar con Deshacer o Ctrl+Z
        model.addAttribute("hayTareasBorradas", papeleraTareas.hayPersonal(idUsuario));
        model.addAttribute("estados", EstadoTareaEnum.values());
        return "listaTareas";
    }

    // Calendario mensual de las tareas personales con fechas. Sin mes, el mes actual.
    @GetMapping("/usuarios/{id}/calendario")
    public String calendarioTareas(@PathVariable(value="id") Long idUsuario,
                                   @RequestParam(value="mes", required=false) YearMonth mes,
                                   Model model) {
        comprobarUsuarioLogeado(idUsuario);

        LocalDate hoy = LocalDate.now();
        YearMonth mesMostrado = mes != null ? mes : YearMonth.from(hoy);
        List<TareaData> tareas = tareaService.tareasUsuarioEnPeriodo(idUsuario,
                CalendarioMes.primerDiaVisible(mesMostrado), CalendarioMes.ultimoDiaVisible(mesMostrado));
        UsuarioData usuario = usuarioService.findById(idUsuario);
        model.addAttribute("usuario", usuario);
        model.addAttribute("calendario", new CalendarioMes(mesMostrado, hoy, tareas));
        model.addAttribute("titulo", "Mi calendario");
        model.addAttribute("subtitulo", "Tareas de " + (usuario.getNombre() != null ? usuario.getNombre() : usuario.getEmail()));
        model.addAttribute("urlCalendario", "/usuarios/" + idUsuario + "/calendario");
        model.addAttribute("urlLista", "/usuarios/" + idUsuario + "/tareas");
        // Al pulsar una tarea se abre su formulario de edición: /tareas/{id}/editar
        model.addAttribute("urlTareas", "/tareas/");
        return "calendario";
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
                                          @RequestParam(value="buscar", required=false) String buscar,
                                          RedirectAttributes redirect, HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        comprobarUsuarioLogeado(tarea.getUsuarioId());

        papeleraTareas.guarda(tareaService.borraTarea(idTarea));
        redirect.addFlashAttribute("tareaBorrada", tarea.getTitulo());
        añadeFiltros(redirect, idCategoria, soloDestacadas, verCompletadas, filtroEstado, buscar);
        return "redirect:/usuarios/" + tarea.getUsuarioId() + "/tareas";
    }

    // Deshace el último borrado de una tarea personal del usuario (botón Deshacer o Ctrl+Z / ⌘+Z)
    @PostMapping("/usuarios/{id}/tareas/deshacer-borrado")
    public String deshacerBorradoTarea(@PathVariable(value="id") Long idUsuario,
                                       @RequestParam(value="categoria", required=false) Long idCategoria,
                                       @RequestParam(value="destacadas", defaultValue="false") boolean soloDestacadas,
                                       @RequestParam(value="completadas", defaultValue="false") boolean verCompletadas,
                                       @RequestParam(value="filtroEstado", required=false) EstadoTareaEnum filtroEstado,
                                       @RequestParam(value="buscar", required=false) String buscar,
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
        añadeFiltros(redirect, idCategoria, soloDestacadas, verCompletadas, filtroEstado, buscar);
        return "redirect:/usuarios/" + idUsuario + "/tareas";
    }

    // Cambia el estado de la tarea y vuelve al listado con los mismos filtros que tenía
    @PostMapping("/tareas/{id}/estado")
    public String cambiaEstadoTarea(@PathVariable(value="id") Long idTarea, @RequestParam EstadoTareaEnum estado,
                                    @RequestParam(value="categoria", required=false) Long idCategoria,
                                    @RequestParam(value="destacadas", defaultValue="false") boolean soloDestacadas,
                                    @RequestParam(value="completadas", defaultValue="false") boolean verCompletadas,
                                    @RequestParam(value="filtroEstado", required=false) EstadoTareaEnum filtroEstado,
                                    @RequestParam(value="buscar", required=false) String buscar,
                                    RedirectAttributes flash, HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        comprobarUsuarioLogeado(tarea.getUsuarioId());

        tareaService.cambiaEstadoTarea(idTarea, estado);
        flash.addFlashAttribute("mensaje", "Estado de la tarea modificado correctamente");
        añadeFiltros(flash, idCategoria, soloDestacadas, verCompletadas, filtroEstado, buscar);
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
                                       @RequestParam(value="buscar", required=false) String buscar,
                                       RedirectAttributes redirect, HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        comprobarUsuarioLogeado(tarea.getUsuarioId());

        tareaService.cambiaDestacada(idTarea, destacada);
        añadeFiltros(redirect, idCategoria, soloDestacadas, verCompletadas, filtroEstado, buscar);
        return "redirect:/usuarios/" + tarea.getUsuarioId() + "/tareas";
    }

    // URL del listado con los filtros activos indicados (sin la búsqueda): la del enlace Quitar búsqueda
    private String urlListado(String ruta, Long idCategoria, boolean soloDestacadas, boolean verCompletadas,
                              EstadoTareaEnum estado) {
        UriComponentsBuilder url = UriComponentsBuilder.fromPath(ruta);
        if (idCategoria != null) {
            url.queryParam("categoria", idCategoria);
        }
        if (soloDestacadas) {
            url.queryParam("destacadas", true);
        }
        if (verCompletadas) {
            url.queryParam("completadas", true);
        }
        if (estado != null) {
            url.queryParam("estado", estado);
        }
        return url.toUriString();
    }

    // Añade a la redirección los filtros activos del listado, para volver a él tal como estaba.
    // El filtro de estado llega de los formularios como filtroEstado (para no chocar con el
    // estado nuevo de la tarea) y vuelve al listado como estado, que es como lo lee el listado.
    private void añadeFiltros(RedirectAttributes redirect, Long idCategoria, boolean soloDestacadas,
                              boolean verCompletadas, EstadoTareaEnum filtroEstado, String buscar) {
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
        if (buscar != null && !buscar.trim().isEmpty()) {
            redirect.addAttribute("buscar", buscar);
        }
    }
}
