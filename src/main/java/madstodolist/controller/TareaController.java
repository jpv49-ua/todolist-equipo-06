package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.config.Mensajes;
import madstodolist.authentication.PapeleraTareas;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.controller.exception.TareaNotFoundException;
import madstodolist.dto.AgendaDias;
import madstodolist.dto.CalendarioMes;
import madstodolist.dto.CambioLote;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.model.PrioridadTareaEnum;
import madstodolist.service.CategoriaService;
import madstodolist.service.TareaService;
import madstodolist.service.TareaServiceException;
import madstodolist.service.UsuarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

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
    Mensajes mensajes;

    @Autowired
    PapeleraTareas papeleraTareas;

    private void comprobarUsuarioLogeado(Long idUsuario) {
        Long idUsuarioLogeado = managerUserSession.usuarioLogeado();
        if (!idUsuario.equals(idUsuarioLogeado))
            throw new UsuarioNoLogeadoException();
    }

    // El formulario vacío, o con lo escrito si falló al crearla (lo usa nuevaTarea)
    private String formNuevaTarea(Long idUsuario, TareaData tareaData, String volver, Model model,
                                  HttpSession session) {
        return formNuevaTarea(idUsuario, tareaData, null, volver, model, session);
    }

    // Con copiar (Duplicar), el formulario sale relleno con los datos de esa tarea, que tiene que ser
    // una tarea personal del mismo usuario
    @GetMapping("/usuarios/{id}/tareas/nueva")
    public String formNuevaTarea(@PathVariable(value="id") Long idUsuario,
                                 @ModelAttribute TareaData tareaData,
                                 @RequestParam(value="copiar", required=false) Long copiar,
                                 @RequestParam(value="volver", required=false) String volver, Model model,
                                 HttpSession session) {

        comprobarUsuarioLogeado(idUsuario);
        if (copiar != null) {
            TareaData original = tareaService.findById(copiar);
            if (original == null || original.getEquipoId() != null || !idUsuario.equals(original.getUsuarioId())) {
                throw new TareaNotFoundException();
            }
            CopiaTarea.rellena(tareaData, original, mensajes);
        }
        // Adónde volver al crearla o al cancelar: la página desde la que se abrió (ver Volver)
        model.addAttribute("volver", Volver.seguro(volver, "/usuarios/" + idUsuario + "/tareas"));

        UsuarioData usuario = usuarioService.findById(idUsuario);
        model.addAttribute("usuario", usuario);
        model.addAttribute("categorias", categoriaService.allCategoriasUsuario(idUsuario));
        model.addAttribute("prioridades", PrioridadTareaEnum.values());
        // Una tarea nueva sale «Sin prioridad» salvo que se elija una
        return "formNuevaTarea";
    }

    @PostMapping("/usuarios/{id}/tareas/nueva")
    public String nuevaTarea(@PathVariable(value="id") Long idUsuario, @ModelAttribute TareaData tareaData,
                             @RequestParam(value = "prioridad", required = false) String prioridadEnviada,
                             @RequestParam(value="volver", required=false) String volver,
                             Model model, RedirectAttributes flash,
                             HttpSession session) {

        comprobarUsuarioLogeado(idUsuario);

        // Las fechas y la recurrencia se comprueban antes de crear la tarea, para no crearla a medias.
        // Si no valen, o el título está vacío, se vuelve al formulario con el error y con lo que se
        // había escrito.
        TareaData nueva;
        try {
            tareaService.compruebaTextos(tareaData.getTitulo(), tareaData.getDescripcion());
            tareaService.compruebaFechas(tareaData.getFechaInicio(), tareaData.getFechaFin());
            tareaService.compruebaRecurrencia(tareaData.getRecurrencia(),
                    tareaData.getFechaInicio(), tareaData.getFechaFin());
            nueva = tareaService.nuevaTareaUsuario(idUsuario, tareaData.getTitulo());
        } catch (TareaServiceException e) {
            model.addAttribute("error", mensajes.error(e));
            return formNuevaTarea(idUsuario, tareaData, volver, model, session);
        }

        tareaService.asignaCategorias(nueva.getId(), tareaData.getCategoriaIds());
        // Vacía (elegida «Sin prioridad») deja la tarea sin prioridad; si no se envía, se queda la de por defecto
        if (prioridadEnviada != null) {
            tareaService.asignaPrioridad(nueva.getId(), tareaData.getPrioridad());
        }
        tareaService.asignaFechas(nueva.getId(), tareaData.getFechaInicio(), tareaData.getFechaFin());
        tareaService.asignaRecurrencia(nueva.getId(), tareaData.getRecurrencia());
        tareaService.asignaDescripcion(nueva.getId(), tareaData.getDescripcion());
        flash.addFlashAttribute("mensaje", mensajes.texto("tarea.creada"));
        return Volver.redirige(volver, "/usuarios/" + idUsuario + "/tareas");
     }

    @GetMapping("/usuarios/{id}/tareas")
    public String listadoTareas(@PathVariable(value="id") Long idUsuario,
                                @RequestParam(value="categoria", required=false) Long idCategoria,
                                @RequestParam(value="destacadas", defaultValue="false") boolean soloDestacadas,
                                @RequestParam(value="vencidas", defaultValue="false") boolean soloVencidas,
                                @RequestParam(value="completadas", defaultValue="false") boolean verCompletadas,
                                @RequestParam(value="estado", required=false) EstadoTareaEnum estado,
                                @RequestParam(value="orden", required=false) String orden,
                                @RequestParam(value="buscar", required=false) String buscar,
                                @RequestParam(value="quitar", defaultValue="false") boolean quitar,
                                @RequestParam(value="vista", required=false) String vista,
                                Model model, HttpSession session, HttpServletRequest request,
                                RedirectAttributes redirect) {

        comprobarUsuarioLogeado(idUsuario);

        String ordenSeleccionado = OrdenTareas.elige(orden, session);
        // Los filtros se recuerdan, como en Estados: al volver sin ninguno en la URL (desde el menú,
        // otra página o tras guardar una tarea) se redirige con los últimos que se pusieron. Con
        // ?quitar=true se olvidan; al filtrar se guardan (y si no queda ninguno, se olvidan).
        // El orden no cuenta: lo recuerda OrdenTareas aparte. «Destacadas» del menú
        // (?destacadas=true&vista=destacadas) es una vista aparte: no guarda ni olvida nada.
        String query = queryFiltros(idCategoria, soloDestacadas, soloVencidas, verCompletadas, estado, buscar);
        boolean vistaDestacadas = "destacadas".equals(vista);
        boolean conFiltrosEnLaUrl = request.getParameterMap().keySet().stream()
                .anyMatch(nombre -> !nombre.equals("orden") && !nombre.equals("quitar"));
        if (vistaDestacadas) {
            // Se muestra tal cual, sin tocar los filtros recordados
        } else if (quitar) {
            session.removeAttribute(FILTROS_SESION);
        } else if (!conFiltrosEnLaUrl) {
            Object guardada = session.getAttribute(FILTROS_SESION);
            if (guardada instanceof String) {
                // Sin perder el aviso de la acción anterior (p. ej., «Tarea creada correctamente»)
                FlashReenvio.reenvia(request, redirect);
                return "redirect:/usuarios/" + idUsuario + "/tareas?" + guardada;
            }
        } else if (query.isEmpty()) {
            session.removeAttribute(FILTROS_SESION);
        } else {
            session.setAttribute(FILTROS_SESION, query);
        }
        model.addAttribute("hayFiltros", !vistaDestacadas && !query.isEmpty());
        model.addAttribute("vistaDestacadas", vistaDestacadas);

        UsuarioData usuario = usuarioService.findById(idUsuario);
        List<TareaData> tareas = OrdenTareas.aplica(
                soloVencidas(tareaService.allTareasUsuario(idUsuario, idCategoria, soloDestacadas, verCompletadas,
                        estado, buscar), soloVencidas),
                ordenSeleccionado);
        model.addAttribute("ordenSeleccionado", ordenSeleccionado);
        model.addAttribute("usuario", usuario);
        model.addAttribute("tareas", tareas);
        model.addAttribute("categorias", categoriaService.allCategoriasUsuario(idUsuario));
        model.addAttribute("categoriaSeleccionada", idCategoria);
        model.addAttribute("soloDestacadas", soloDestacadas);
        model.addAttribute("soloVencidas", soloVencidas);
        model.addAttribute("verCompletadas", verCompletadas);
        model.addAttribute("estadoSeleccionado", estado);
        model.addAttribute("buscar", buscar);
        model.addAttribute("urlQuitarBusqueda", urlListado("/usuarios/" + idUsuario + "/tareas",
                idCategoria, soloDestacadas, soloVencidas, verCompletadas, estado));
        // Si hay tareas personales borradas, se pueden recuperar con Deshacer o Ctrl+Z
        model.addAttribute("hayTareasBorradas", papeleraTareas.hayPersonal(idUsuario));
        model.addAttribute("estados", EstadoTareaEnum.values());
        // Calendario (del selector de vista) lleva los filtros que también tiene: categoría y estado
        String filtrosCalendario = EstadosCalendario.query(idCategoria, estado);
        model.addAttribute("urlCalendario", "/usuarios/" + idUsuario + "/calendario"
                + (filtrosCalendario.isEmpty() ? "" : "?" + filtrosCalendario));
        // Las de sus equipos que tiene asignadas, aparte y sin los filtros del listado personal
        model.addAttribute("asignadas", tareaService.tareasDeEquipoAsignadas(idUsuario));
        return "listaTareas";
    }

    // Hoy: las tareas pendientes (personales y de equipo asignadas) que vencieron o vencen hoy,
    // mañana o en los próximos 7 días, agrupadas (ver AgendaDias). Solo el propio usuario (401).
    @GetMapping("/usuarios/{id}/hoy")
    public String hoy(@PathVariable(value="id") Long idUsuario, Model model) {
        comprobarUsuarioLogeado(idUsuario);
        List<TareaData> tareas = new ArrayList<>(tareaService.allTareasUsuario(idUsuario));
        tareas.addAll(tareaService.tareasDeEquipoAsignadas(idUsuario));
        model.addAttribute("usuario", usuarioService.findById(idUsuario));
        model.addAttribute("agenda", new AgendaDias(LocalDate.now(), tareas, LocaleContextHolder.getLocale()));
        return "hoy";
    }

    // Calendario mensual de las tareas personales con fechas. Sin mes, el mes actual.
    @GetMapping("/usuarios/{id}/calendario")
    public String calendarioTareas(@PathVariable(value="id") Long idUsuario,
                                   @RequestParam(value="mes", required=false) YearMonth mes,
                                   @RequestParam(value="estado", required=false) EstadoTareaEnum estado,
                                   @RequestParam(value="categoria", required=false) Long idCategoria,
                                   Model model) {
        comprobarUsuarioLogeado(idUsuario);

        LocalDate hoy = LocalDate.now();
        YearMonth mesMostrado = mes != null ? mes : YearMonth.from(hoy);
        List<TareaData> tareas = tareaService.tareasUsuarioEnPeriodo(idUsuario,
                CalendarioMes.primerDiaVisible(mesMostrado), CalendarioMes.ultimoDiaVisible(mesMostrado));
        // Con estado, solo las tareas en ese estado, y con categoría, solo las que la tienen, como en el listado
        if (estado != null) {
            tareas = tareas.stream().filter(tarea -> tarea.getEstado() == estado).collect(Collectors.toList());
        }
        if (idCategoria != null) {
            tareas = tareas.stream()
                    .filter(tarea -> tarea.getCategorias().stream().anyMatch(c -> idCategoria.equals(c.getId())))
                    .collect(Collectors.toList());
        }
        UsuarioData usuario = usuarioService.findById(idUsuario);
        model.addAttribute("usuario", usuario);
        model.addAttribute("calendario", new CalendarioMes(mesMostrado, hoy, tareas, LocaleContextHolder.getLocale()));
        model.addAttribute("titulo", mensajes.texto("calendario.mio"));
        model.addAttribute("subtitulo", mensajes.texto("calendario.tareasDe",
                usuario.getNombre() != null ? usuario.getNombre() : usuario.getEmail()));
        model.addAttribute("urlCalendario", "/usuarios/" + idUsuario + "/calendario");
        // Lista lleva al listado con los mismos filtros (usa los mismos nombres: categoria y estado)
        String filtros = EstadosCalendario.query(idCategoria, estado);
        model.addAttribute("urlLista", "/usuarios/" + idUsuario + "/tareas" + (filtros.isEmpty() ? "" : "?" + filtros));
        model.addAttribute("urlEstadisticas", "/usuarios/" + idUsuario + "/estadisticas");
        // Al pulsar una tarea se abre su detalle: /tareas/{id}
        model.addAttribute("urlTareas", "/tareas/");
        // Al pulsar un día se crea una tarea con ese día de inicio
        model.addAttribute("urlNuevaTarea", "/usuarios/" + idUsuario + "/tareas/nueva");
        // Los chips de filtros: sus categorías y los estados que salen en el calendario (sin descartadas)
        model.addAttribute("mes", mesMostrado.toString());
        model.addAttribute("categorias", categoriaService.allCategoriasUsuario(idUsuario));
        model.addAttribute("categoriaSeleccionada", idCategoria);
        model.addAttribute("estados", EstadosCalendario.VISIBLES);
        model.addAttribute("estadoSeleccionado", estado);
        // Para que Hoy y las flechas de mes conserven los filtros
        model.addAttribute("filtrosCalendario", filtros);
        return "calendario";
    }

    // Arrastrar una tarea personal a otro día del calendario: mueve sus fechas «dias» días (ver
    // MoverFechas) y vuelve al calendario del mismo mes. Solo su dueño (401).
    @PostMapping("/tareas/{id}/fechas/mover")
    public String mueveFechasTarea(@PathVariable(value="id") Long idTarea,
                                   @RequestParam("dias") long dias,
                                   @RequestParam(value="volver", required=false) String volver,
                                   RedirectAttributes flash) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null || tarea.getEquipoId() != null) {
            throw new TareaNotFoundException();
        }
        comprobarUsuarioLogeado(tarea.getUsuarioId());
        MoverFechas.mueve(tareaService, mensajes, idTarea, dias, flash);
        return Volver.redirige(volver, "/usuarios/" + tarea.getUsuarioId() + "/calendario");
    }

    // Datos que necesita el formulario de edición de una tarea personal, además de tareaData
    private void preparaFormEditarTarea(TareaData tarea, String volver, Model model) {
        // Adónde volver al guardar o al cancelar: la página desde la que se abrió (ver Volver)
        model.addAttribute("volver", Volver.seguro(volver, "/usuarios/" + tarea.getUsuarioId() + "/tareas"));
        model.addAttribute("usuario", usuarioService.findById(tarea.getUsuarioId()));
        model.addAttribute("tarea", tarea);
        model.addAttribute("categorias", categoriaService.allCategoriasUsuario(tarea.getUsuarioId()));
        model.addAttribute("prioridades", PrioridadTareaEnum.values());
    }

    @GetMapping("/tareas/{id}/editar")
    public String formEditaTarea(@PathVariable(value="id") Long idTarea, @ModelAttribute TareaData tareaData,
                                 @RequestParam(value="volver", required=false) String volver, Model model, HttpSession session) {

        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        comprobarUsuarioLogeado(tarea.getUsuarioId());

        preparaFormEditarTarea(tarea, volver, model);
        tareaData.setTitulo(tarea.getTitulo());
        tareaData.setCategoriaIds(tarea.getCategoriaIds());
        tareaData.setPrioridad(tarea.getPrioridad());
        tareaData.setFechaInicio(tarea.getFechaInicio());
        tareaData.setFechaFin(tarea.getFechaFin());
        tareaData.setRecurrencia(tarea.getRecurrencia());
        tareaData.setDescripcion(tarea.getDescripcion());
        return "formEditarTarea";
    }

    @PostMapping("/tareas/{id}/editar")
    public String grabaTareaModificada(@PathVariable(value="id") Long idTarea, @ModelAttribute TareaData tareaData,
                                       @RequestParam(value = "prioridad", required = false) String prioridadEnviada,
                                       @RequestParam(value="volver", required=false) String volver,
                                       Model model, RedirectAttributes flash, HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        Long idUsuario = tarea.getUsuarioId();

        comprobarUsuarioLogeado(idUsuario);

        // Las fechas y la recurrencia se comprueban antes de tocar la tarea, para no dejarla a medias.
        // Si no valen, se vuelve al formulario con el error y con lo que se había escrito.
        try {
            tareaService.compruebaTextos(tareaData.getTitulo(), tareaData.getDescripcion());
            tareaService.compruebaFechas(tareaData.getFechaInicio(), tareaData.getFechaFin());
            tareaService.compruebaRecurrencia(tareaData.getRecurrencia(),
                    tareaData.getFechaInicio(), tareaData.getFechaFin());
        } catch (TareaServiceException e) {
            model.addAttribute("error", mensajes.error(e));
            preparaFormEditarTarea(tarea, volver, model);
            return "formEditarTarea";
        }

        tareaService.modificaTarea(idTarea, tareaData.getTitulo());
        tareaService.asignaCategorias(idTarea, tareaData.getCategoriaIds());
        // Vacía (elegida «Sin prioridad») la quita; si no se envía, no se toca
        if (prioridadEnviada != null) {
            tareaService.asignaPrioridad(idTarea, tareaData.getPrioridad());
        }
        tareaService.asignaFechas(idTarea, tareaData.getFechaInicio(), tareaData.getFechaFin());
        tareaService.asignaRecurrencia(idTarea, tareaData.getRecurrencia());
        tareaService.asignaDescripcion(idTarea, tareaData.getDescripcion());
        flash.addFlashAttribute("mensaje", mensajes.texto("tarea.modificada"));
        return Volver.redirige(volver, "/usuarios/" + tarea.getUsuarioId() + "/tareas");
    }

    // Detalle de una tarea personal, de solo lectura como el de las de equipo. Con
    // ?editar=descripcion, en lugar del texto de la descripción sale el formulario para cambiarla.
    @GetMapping("/tareas/{id}")
    public String detalleTarea(@PathVariable(value="id") Long idTarea, @ModelAttribute TareaData tareaData,
                               @RequestParam(value="volver", required=false) String volver,
                               @RequestParam(value="editar", required=false) String editar,
                               Model model, HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        comprobarUsuarioLogeado(tarea.getUsuarioId());

        UsuarioData usuario = usuarioService.findById(tarea.getUsuarioId());
        model.addAttribute("usuario", usuario);
        model.addAttribute("tarea", tarea);
        model.addAttribute("volver", Volver.seguro(volver, "/usuarios/" + tarea.getUsuarioId() + "/tareas"));
        model.addAttribute("editandoDescripcion", "descripcion".equals(editar));
        tareaData.setDescripcion(tarea.getDescripcion());
        return "detalleTarea";
    }

    @PostMapping("/tareas/{id}/descripcion")
    public String guardaDescripcion(@PathVariable(value="id") Long idTarea, @ModelAttribute TareaData tareaData,
                                   @RequestParam(value="volver", required=false) String volver,
                                   Model model, RedirectAttributes flash, HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        comprobarUsuarioLogeado(tarea.getUsuarioId());

        try {
            tareaService.guardaDescripcion(idTarea, tareaData.getDescripcion());
        } catch (TareaServiceException e) {
            // Si la descripción no es válida, se vuelve a pintar la página con el error y lo escrito
            model.addAttribute("error", mensajes.error(e));
            model.addAttribute("usuario", usuarioService.findById(tarea.getUsuarioId()));
            model.addAttribute("tarea", tarea);
            model.addAttribute("volver", Volver.seguro(volver, "/usuarios/" + tarea.getUsuarioId() + "/tareas"));
            model.addAttribute("editandoDescripcion", true);
            return "detalleTarea";
        }
        flash.addFlashAttribute("mensaje", mensajes.texto("tarea.descripcionGuardada"));
        return Volver.redirige(volver, "/usuarios/" + tarea.getUsuarioId() + "/tareas");
    }

    // Marcar una subtarea (casilla de la descripción) desde el detalle. subtareas.js lo envía con
    // fetch y la cabecera X-Requested-With, y entonces responde 204 sin redirigir
    @PostMapping("/tareas/{id}/subtareas/{indice}")
    public Object marcaSubtarea(@PathVariable(value="id") Long idTarea, @PathVariable(value="indice") int indice,
                                @RequestParam(value="hecha") boolean hecha,
                                @RequestParam(value="volver", required=false) String volver,
                                @RequestHeader(value="X-Requested-With", required=false) String conFetch) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }
        comprobarUsuarioLogeado(tarea.getUsuarioId());
        if (!tareaService.marcaSubtarea(idTarea, indice, hecha)) {
            throw new TareaNotFoundException();
        }
        return RespuestaFetch.subtarea(conFetch, "/tareas/" + idTarea, volver);
    }

    // Cambiar el título desde Mis tareas, sin el formulario Editar (tituloEnLinea.js, con fetch)
    @PostMapping("/tareas/{id}/titulo")
    public Object cambiaTitulo(@PathVariable(value="id") Long idTarea,
                               @RequestParam(value="titulo", required=false) String titulo,
                               @RequestParam(value="volver", required=false) String volver,
                               @RequestHeader(value="X-Requested-With", required=false) String conFetch,
                               RedirectAttributes flash) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }
        comprobarUsuarioLogeado(tarea.getUsuarioId());
        return RespuestaFetch.titulo(conFetch, () -> tareaService.cambiaTitulo(idTarea, titulo).getTitulo(),
                volver, "/usuarios/" + tarea.getUsuarioId() + "/tareas", mensajes, flash);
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
                                          @RequestParam(value="vencidas", defaultValue="false") boolean soloVencidas,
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
        añadeFiltros(redirect, idCategoria, soloDestacadas, soloVencidas, verCompletadas, filtroEstado, buscar);
        return "redirect:/usuarios/" + tarea.getUsuarioId() + "/tareas";
    }

    // Deshace el último borrado de una tarea personal del usuario (botón Deshacer o Ctrl+Z / ⌘+Z)
    @PostMapping("/usuarios/{id}/tareas/deshacer-borrado")
    public String deshacerBorradoTarea(@PathVariable(value="id") Long idUsuario,
                                       @RequestParam(value="categoria", required=false) Long idCategoria,
                                       @RequestParam(value="destacadas", defaultValue="false") boolean soloDestacadas,
                                       @RequestParam(value="vencidas", defaultValue="false") boolean soloVencidas,
                                       @RequestParam(value="completadas", defaultValue="false") boolean verCompletadas,
                                       @RequestParam(value="filtroEstado", required=false) EstadoTareaEnum filtroEstado,
                                       @RequestParam(value="buscar", required=false) String buscar,
                                       RedirectAttributes redirect, HttpSession session) {
        comprobarUsuarioLogeado(idUsuario);

        // Lo último que se hizo: un borrado (se recuperan las tareas) o una acción en lote (se vuelve atrás)
        CambioLote ultimo = papeleraTareas.sacaUltimoLotePersonal(idUsuario);
        if (ultimo == null || ultimo.isBorrado()) {
            restauraLote(ultimo == null ? List.of() : ultimo.getAntes(), tareaService, mensajes, redirect);
        } else {
            tareaService.deshaceCambioLote(ultimo);
            redirect.addFlashAttribute("mensaje", mensajes.texto("lote.deshecho", mensajeLote(ultimo.getAccion(), ultimo.getAntes().size())));
        }
        añadeFiltros(redirect, idCategoria, soloDestacadas, soloVencidas, verCompletadas, filtroEstado, buscar);
        return "redirect:/usuarios/" + idUsuario + "/tareas";
    }

    // Recupera las tareas de un lote borrado (una, o varias si se borraron en lote) y deja el mensaje
    // para la pantalla. Si alguna ya no se puede recuperar, recupera las demás y lo avisa. Lo usan
    // también las tareas de equipo.
    static void restauraLote(List<TareaData> lote, TareaService tareaService, Mensajes mensajes,
                             RedirectAttributes redirect) {
        if (lote.isEmpty()) {
            redirect.addFlashAttribute("error", mensajes.texto("tarea.deshacer.nada"));
            return;
        }
        int recuperadas = 0;
        String error = null;
        for (TareaData tarea : lote) {
            try {
                tareaService.restauraTarea(tarea);
                recuperadas++;
            } catch (TareaServiceException e) {
                error = mensajes.error(e);
            }
        }
        if (recuperadas > 0) {
            redirect.addFlashAttribute("mensaje", lote.size() == 1
                    ? mensajes.texto("tarea.deshacer.recuperada", lote.get(0).getTitulo())
                    : mensajes.texto(recuperadas == 1 ? "tarea.deshacer.recuperadasUna" : "tarea.deshacer.recuperadasVarias",
                            String.valueOf(recuperadas)));
        }
        if (error != null) {
            redirect.addFlashAttribute("error", mensajes.texto(lote.size() == 1 ? "tarea.deshacer.error"
                    : "tarea.deshacer.errorVarias", error));
        }
    }

    // Acciones en lote de Mis tareas (la barra que aparece al marcar tareas): marcar como hechas,
    // destacar o quitar la estrella, poner prioridad, añadir una categoría o borrar. Todas las
    // tareas tienen que ser personales del usuario logeado. Si alguna no lo es o ya no existe
    // (p. ej., se borró en otra pestaña), no se cambia ninguna y se explica por qué, sin decir
    // nada de las tareas ajenas. Vuelve al listado con los mismos filtros. El borrado se puede
    // deshacer entero.
    @PostMapping("/usuarios/{id}/tareas/lote")
    public String accionEnLote(@PathVariable(value="id") Long idUsuario,
                               @RequestParam(value="ids", required=false) List<Long> ids,
                               @RequestParam(value="accion", required=false) String accion,
                               @RequestParam(value="valor", required=false) String valor,
                               @RequestParam(value="categoria", required=false) Long idCategoria,
                               @RequestParam(value="destacadas", defaultValue="false") boolean soloDestacadas,
                               @RequestParam(value="vencidas", defaultValue="false") boolean soloVencidas,
                               @RequestParam(value="completadas", defaultValue="false") boolean verCompletadas,
                               @RequestParam(value="filtroEstado", required=false) EstadoTareaEnum filtroEstado,
                               @RequestParam(value="buscar", required=false) String buscar,
                               RedirectAttributes redirect) {
        comprobarUsuarioLogeado(idUsuario);
        long noValidas = ids == null ? 0 : ids.stream()
                .map(idTarea -> idTarea == null ? null : tareaService.findById(idTarea))
                .filter(tarea -> tarea == null || tarea.getEquipoId() != null || !idUsuario.equals(tarea.getUsuarioId()))
                .count();
        añadeFiltros(redirect, idCategoria, soloDestacadas, soloVencidas, verCompletadas, filtroEstado, buscar);
        if (noValidas > 0) {
            redirect.addFlashAttribute("error", mensajes.texto(noValidas == 1 ? "lote.error.noValidasUna"
                    : "lote.error.noValidasVarias", String.valueOf(noValidas)));
            return "redirect:/usuarios/" + idUsuario + "/tareas";
        }

        try {
            CambioLote cambio = tareaService.aplicaLote(ids, accion, valor, idUsuario);
            List<TareaData> copias = cambio.getAntes();
            if (cambio.isBorrado()) {
                papeleraTareas.guardaLote(copias);
                redirect.addFlashAttribute("tareaBorrada", copias.get(0).getTitulo());
                redirect.addFlashAttribute("tareasBorradas", copias.size());
            } else {
                // Como el borrado, se puede deshacer: sale el aviso con Deshacer (y vale Ctrl+Z)
                papeleraTareas.guardaCambio(cambio);
                redirect.addFlashAttribute("avisoDeshacer", mensajeLote(accion, copias.size()));
            }
        } catch (TareaServiceException e) {
            redirect.addFlashAttribute("error", mensajes.error(e));
        }
        return "redirect:/usuarios/" + idUsuario + "/tareas";
    }

    // «2 tareas destacadas», «Prioridad cambiada en 1 tarea»… (lote.<acción>.una / .varias)
    private String mensajeLote(String accion, int n) {
        String clave = List.of("hecha", "destacar", "quitarDestacada", "prioridad").contains(accion) ? accion : "categoria";
        return mensajes.texto("lote." + clave + (n == 1 ? ".una" : ".varias"), String.valueOf(n));
    }

    // Cambia el estado de la tarea y vuelve al listado con los mismos filtros que tenía
    @PostMapping("/tareas/{id}/estado")
    public String cambiaEstadoTarea(@PathVariable(value="id") Long idTarea, @RequestParam EstadoTareaEnum estado,
                                    @RequestParam(value="categoria", required=false) Long idCategoria,
                                    @RequestParam(value="destacadas", defaultValue="false") boolean soloDestacadas,
                                    @RequestParam(value="vencidas", defaultValue="false") boolean soloVencidas,
                                    @RequestParam(value="completadas", defaultValue="false") boolean verCompletadas,
                                    @RequestParam(value="filtroEstado", required=false) EstadoTareaEnum filtroEstado,
                                    @RequestParam(value="buscar", required=false) String buscar,
                                    @RequestParam(value="volver", required=false) String volver,
                                    RedirectAttributes flash, HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        comprobarUsuarioLogeado(tarea.getUsuarioId());

        TareaData despues = tareaService.cambiaEstadoTarea(idTarea, estado, managerUserSession.usuarioLogeado());
        flash.addFlashAttribute("mensaje", mensajeCambioEstado(tarea, despues));
        // Desde otra vista (p. ej. Hoy) se vuelve a ella
        if (Volver.esRutaLocal(volver)) {
            return Volver.redirige(volver, null);
        }
        añadeFiltros(flash, idCategoria, soloDestacadas, soloVencidas, verCompletadas, filtroEstado, buscar);
        return "redirect:/usuarios/" + tarea.getUsuarioId() + "/tareas";
    }

    // Mensaje tras cambiar el estado: el aviso de la siguiente repetición si se ha creado, o el de siempre
    private String mensajeCambioEstado(TareaData antes, TareaData despues) {
        String repeticion = mensajeSiguienteRepeticion(antes, despues, mensajes);
        return repeticion != null ? repeticion : mensajes.texto("tarea.estadoModificado");
    }

    // Aviso de que, al cambiar el estado, se ha creado la siguiente repetición de una tarea recurrente
    // (null si no). La tarea original solo pierde la recurrencia cuando se crea esa repetición.
    // Lo usan también las tareas de equipo.
    static String mensajeSiguienteRepeticion(TareaData antes, TareaData despues, Mensajes mensajes) {
        if (antes.getRecurrencia() != null && despues.getRecurrencia() == null) {
            return mensajes.texto("tarea.siguienteRepeticion", antes.getTitulo());
        }
        return null;
    }

    // Marca o desmarca la tarea como destacada (la estrella del listado). Vuelve al
    // listado con los mismos filtros que tenía (categoría, solo destacadas y completadas).
    @PostMapping("/tareas/{id}/destacada")
    public String cambiaDestacadaTarea(@PathVariable(value="id") Long idTarea,
                                       @RequestParam boolean destacada,
                                       @RequestParam(value="categoria", required=false) Long idCategoria,
                                       @RequestParam(value="destacadas", defaultValue="false") boolean soloDestacadas,
                                       @RequestParam(value="vencidas", defaultValue="false") boolean soloVencidas,
                                       @RequestParam(value="completadas", defaultValue="false") boolean verCompletadas,
                                       @RequestParam(value="filtroEstado", required=false) EstadoTareaEnum filtroEstado,
                                       @RequestParam(value="buscar", required=false) String buscar,
                                       @RequestParam(value="volver", required=false) String volver,
                                    RedirectAttributes redirect, HttpSession session) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null) {
            throw new TareaNotFoundException();
        }

        comprobarUsuarioLogeado(tarea.getUsuarioId());

        tareaService.cambiaDestacada(idTarea, destacada);
        // Desde otra vista (p. ej. Hoy) se vuelve a ella
        if (Volver.esRutaLocal(volver)) {
            return Volver.redirige(volver, null);
        }
        añadeFiltros(redirect, idCategoria, soloDestacadas, soloVencidas, verCompletadas, filtroEstado, buscar);
        return "redirect:/usuarios/" + tarea.getUsuarioId() + "/tareas";
    }

    // Con el filtro «Solo vencidas», solo las tareas sin hacer con la fecha de fin pasada
    static List<TareaData> soloVencidas(List<TareaData> tareas, boolean soloVencidas) {
        return soloVencidas ? tareas.stream().filter(TareaData::isVencida).collect(Collectors.toList()) : tareas;
    }

    // Filtros de Mis tareas recordados en la sesión (la query, sin el orden)
    static final String FILTROS_SESION = "filtrosMisTareas";

    // Query con los filtros activos de Mis tareas, en el mismo orden que el formulario; vacía si no hay
    // ninguno. Es la que se recuerda en la sesión.
    private static String queryFiltros(Long idCategoria, boolean soloDestacadas, boolean soloVencidas,
                                       boolean verCompletadas, EstadoTareaEnum estado, String buscar) {
        UriComponentsBuilder url = UriComponentsBuilder.fromUriString(
                urlListadoBase("", idCategoria, soloDestacadas, soloVencidas, verCompletadas, estado));
        if (buscar != null && !buscar.trim().isEmpty()) {
            url.queryParam("buscar", buscar);
        }
        String query = url.encode().build().getQuery();
        return query == null ? "" : query;
    }

    // URL del listado con los filtros activos indicados (sin la búsqueda): la del enlace Quitar búsqueda
    private String urlListado(String ruta, Long idCategoria, boolean soloDestacadas, boolean soloVencidas,
                              boolean verCompletadas,
                              EstadoTareaEnum estado) {
        return urlListadoBase(ruta, idCategoria, soloDestacadas, soloVencidas, verCompletadas, estado);
    }

    private static String urlListadoBase(String ruta, Long idCategoria, boolean soloDestacadas, boolean soloVencidas,
                                         boolean verCompletadas, EstadoTareaEnum estado) {
        UriComponentsBuilder url = UriComponentsBuilder.fromPath(ruta);
        if (idCategoria != null) {
            url.queryParam("categoria", idCategoria);
        }
        if (soloDestacadas) {
            url.queryParam("destacadas", true);
        }
        if (soloVencidas) {
            url.queryParam("vencidas", true);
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
                              boolean soloVencidas, boolean verCompletadas, EstadoTareaEnum filtroEstado, String buscar) {
        if (idCategoria != null) {
            redirect.addAttribute("categoria", idCategoria);
        }
        if (soloDestacadas) {
            redirect.addAttribute("destacadas", true);
        }
        if (soloVencidas) {
            redirect.addAttribute("vencidas", true);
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
