package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.authentication.PapeleraTareas;
import madstodolist.controller.exception.EquipoNotFoundException;
import madstodolist.controller.exception.TareaNotFoundException;
import madstodolist.controller.exception.UsuarioNoAdministradorException;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.controller.exception.UsuarioNoMiembroEquipoException;
import madstodolist.dto.CalendarioMes;
import madstodolist.dto.ColumnaReparto;
import madstodolist.dto.EquipoData;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.model.PrioridadTareaEnum;
import madstodolist.service.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;
import madstodolist.controller.exception.UsuarioNoLiderEquipoException;
import madstodolist.dto.RolEquipoData;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Map;
import javax.servlet.http.HttpSession;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.Objects;
import java.util.HashMap;
import java.util.Optional;
import java.util.stream.Collectors;

@Controller
public class EquipoController {

    @Autowired
    EquipoService equipoService;

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    ManagerUserSession managerUserSession;

    @Autowired
    PapeleraTareas papeleraTareas;

    @Autowired
    TareaService tareaService;

    @Autowired
    HitoService hitoService;

    @Autowired
    CategoriaService categoriaService;

    @Autowired
    RolEquipoService rolEquipoService;

    @Autowired
    SolicitudEquipoService solicitudEquipoService;

    // Comprueba que hay un usuario logeado y lo devuelve.
    // Si no lo hay se devuelve un 401
    private UsuarioData comprobarUsuarioLogeado() {
        Long idUsuarioLogeado = managerUserSession.usuarioLogeado();
        if (idUsuarioLogeado == null)
            throw new UsuarioNoLogeadoException();

        UsuarioData usuario = usuarioService.findById(idUsuarioLogeado);
        if (usuario == null)
            throw new UsuarioNoLogeadoException();
        return usuario;
    }

    // Comprueba que el rol existe y pertenece a ese equipo (404 si no)
    private void comprobarRolDelEquipo(Long idEquipo, Long idRol) {
        RolEquipoData rol = rolEquipoService.rolesEquipo(idEquipo).stream()
                .filter(r -> r.getId().equals(idRol))
                .findFirst()
                .orElse(null);
        if (rol == null) {
            throw new EquipoNotFoundException();
        }
    }

    //Comprueba que la solicitud existe y es de ese equipo (404 si no)
    private void comprobarSolicitudDelEquipo(Long idEquipo, Long idSolicitud) {
        Long idEquipoSolicitud = solicitudEquipoService.equipoDeSolicitud(idSolicitud);
        if (idEquipoSolicitud == null || !idEquipoSolicitud.equals(idEquipo)) {
            throw new EquipoNotFoundException();
        }
    }

    // Comprueba que el usuario logeado es el administrador y lo devuelve.
    // Si no hay usuario logeado o no es administrador se devuelve un 401
    private UsuarioData comprobarAdministrador() {
        UsuarioData usuario = comprobarUsuarioLogeado();
        if (!usuario.isAdmin())
            throw new UsuarioNoAdministradorException();
        return usuario;
    }

    // Comprueba que el equipo existe (404 si no) y que el usuario logeado
    // es miembro del equipo (401 si no), y devuelve el equipo
    private EquipoData comprobarMiembroDeEquipo(Long idEquipo, UsuarioData usuario) {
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

    // Comprueba que el equipo existe (404 si no) y que el usuario puede
    // gestionarlo: o es su líder, o es administrador de la aplicación (401 si no).
    private EquipoData comprobarLiderDeEquipo(Long idEquipo, UsuarioData usuario) {
        EquipoData equipo;
        try {
            equipo = equipoService.recuperarEquipo(idEquipo);
        } catch (EquipoServiceException e) {
            throw new EquipoNotFoundException();
        }
        if (!usuario.isAdmin() && !equipoService.esAdministradorDeEquipo(idEquipo, usuario.getId())) {
            throw new UsuarioNoLiderEquipoException();
        }
        return equipo;
    }

    // Comprueba que la tarea existe y pertenece al equipo indicado (404 si no)
    private TareaData comprobarTareaDeEquipo(Long idEquipo, Long idTarea) {
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null || !idEquipo.equals(tarea.getEquipoId())) {
            throw new TareaNotFoundException();
        }
        return tarea;
    }

    // Devuelve los miembros del equipo ordenados por nombre (o email si no tienen)
    private List<UsuarioData> miembrosOrdenados(Long idEquipo) {
        List<UsuarioData> miembros = equipoService.usuariosEquipo(idEquipo);
        miembros.sort(Comparator.comparing((UsuarioData m) ->
                m.getNombre() != null ? m.getNombre() : m.getEmail(), String.CASE_INSENSITIVE_ORDER));
        return miembros;
    }

    //Si el equipo es privado y el usuario sigue sin ser miembro, el fallo ha sido de contraseña y vale la pena devolverle al formulario para reintentarlo
    private boolean esPrivadoYSigueFuera(Long idEquipo, Long idUsuario) {
        try {
            return equipoService.recuperarEquipo(idEquipo).isPrivado()
                    && !equipoService.esMiembroDeEquipo(idEquipo, idUsuario);
        } catch (EquipoServiceException e) {
            return false;
        }
    }

    // Con buscar, solo los equipos cuyo nombre lo contiene (sin distinguir mayúsculas ni tildes);
    // con mios=true, solo los del usuario
    @GetMapping("/equipos")
    public String listadoEquipos(@RequestParam(value = "buscar", required = false) String buscar,
                                 @RequestParam(value = "mios", defaultValue = "false") boolean mios,
                                 Model model) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        Set<Long> idsEquiposUsuario = equipoService.equiposUsuario(usuario.getId()).stream()
                .map(EquipoData::getId)
                .collect(Collectors.toSet());
        List<EquipoData> equipos = equipoService.buscarEquipos(buscar).stream()
                .filter(equipo -> !mios || idsEquiposUsuario.contains(equipo.getId()))
                .collect(Collectors.toList());

        model.addAttribute("usuario", usuario);
        model.addAttribute("logeado", true);
        model.addAttribute("equipos", equipos);
        model.addAttribute("buscar", buscar == null ? "" : buscar.trim());
        model.addAttribute("mios", mios);
        model.addAttribute("filtrando", mios || (buscar != null && !buscar.isBlank()));
        model.addAttribute("idsEquiposUsuario", idsEquiposUsuario);
        model.addAttribute("idsEquiposSolicitados",
                solicitudEquipoService.equiposSolicitadosPor(usuario.getId()));

        return "listaEquipos";
    }

    @GetMapping("/equipos/{id}")
    public String detalleEquipo(@PathVariable(value="id") Long idEquipo,
                                @RequestParam(value="categoria", required=false) Long idCategoria,
                                @RequestParam(value="destacadas", defaultValue="false") boolean soloDestacadas,
                                @RequestParam(value="vencidas", defaultValue="false") boolean soloVencidas,
                                @RequestParam(value="completadas", defaultValue="false") boolean verCompletadas,
                                @RequestParam(value="estado", required=false) EstadoTareaEnum estado,
                                @RequestParam(value="hito", required=false) Long idHito,
                                @RequestParam(value="orden", required=false) String orden,
                                @RequestParam(value="buscar", required=false) String buscar,
                                Model model, HttpSession session) {
        UsuarioData usuario = comprobarUsuarioLogeado();

        EquipoData equipo;
        List<UsuarioData> miembros;
        try {
            equipo = equipoService.recuperarEquipo(idEquipo);
            miembros = equipoService.usuariosEquipo(idEquipo);
        } catch (EquipoServiceException e) {
            throw new EquipoNotFoundException();
        }

        boolean esMiembro = miembros.stream().anyMatch(m -> m.getId().equals(usuario.getId()));
        boolean solicitudPendiente = !esMiembro
                && solicitudEquipoService.tieneSolicitudPendiente(idEquipo, usuario.getId());
        model.addAttribute("solicitudPendiente", solicitudPendiente);
        boolean esLider = equipoService.esAdministradorDeEquipo(idEquipo, usuario.getId());

        // Ordenamos los miembros: primero el usuario logeado, después por nombre
        miembros.sort(Comparator.comparing((UsuarioData m) -> !m.getId().equals(usuario.getId()))
                .thenComparing(m -> m.getNombre() != null ? m.getNombre() : m.getEmail(),
                        String.CASE_INSENSITIVE_ORDER));

        model.addAttribute("usuario", usuario);
        model.addAttribute("logeado", true);
        model.addAttribute("equipo", equipo);
        model.addAttribute("miembros", miembros);
        model.addAttribute("esMiembro", esMiembro);
        model.addAttribute("esLider", esLider);

        //El líder ve quién ha pedido entrar en el equipo
        if (esLider) {
            model.addAttribute("solicitudes", solicitudEquipoService.solicitudesPendientes(idEquipo));
        }

        // Las tareas del equipo solo las ven sus miembros
        if (esMiembro) {
            // Filtradas por categoría, si se ha elegido una, solo las destacadas si se pide,
            // sin las completadas salvo que se pida verlas, por estado, por hito y por el texto buscado
            String ordenSeleccionado = OrdenTareas.elige(orden, session);
            List<TareaData> tareas = OrdenTareas.aplica(
                    TareaController.soloVencidas(filtraPorHito(tareaService.allTareasEquipo(idEquipo, idCategoria,
                            soloDestacadas, verCompletadas, estado, buscar), idHito), soloVencidas),
                    ordenSeleccionado);
            model.addAttribute("tareas", tareas);
            model.addAttribute("ordenSeleccionado", ordenSeleccionado);
            model.addAttribute("categorias", categoriaService.allCategoriasEquipo(idEquipo));
            model.addAttribute("categoriaSeleccionada", idCategoria);
            model.addAttribute("hitos", hitoService.hitosEquipo(idEquipo));
            model.addAttribute("hitoSeleccionado", idHito);
            model.addAttribute("soloDestacadas", soloDestacadas);
            model.addAttribute("soloVencidas", soloVencidas);
            model.addAttribute("verCompletadas", verCompletadas);
            model.addAttribute("estadoSeleccionado", estado);
            model.addAttribute("buscar", buscar);
            model.addAttribute("urlQuitarBusqueda", urlListado("/equipos/" + idEquipo,
                    idCategoria, soloDestacadas, soloVencidas, verCompletadas, estado, idHito));
            model.addAttribute("estados", EstadoTareaEnum.values());
            // Si hay tareas del equipo borradas, se pueden recuperar con Deshacer o Ctrl+Z
            model.addAttribute("hayTareasBorradas", papeleraTareas.hayDeEquipo(idEquipo));

            // Agrupadas por responsable (una tarea compartida sale en cada uno), dejando fuera
            // las que no tienen
            model.addAttribute("tareasPorMiembro", porResponsable(tareas));
            // Y por cada assignee de GitHub que no es del equipo
            model.addAttribute("tareasPorAjeno", porResponsableDeGitHub(tareas));

            model.addAttribute("tareasSinAsignar", tareas.stream()
                    .filter(TareaData::isSinAsignar)
                    .collect(Collectors.toList()));

            // Roles del equipo y qué roles tiene cada miembro
            model.addAttribute("roles", rolEquipoService.rolesEquipo(idEquipo));
            model.addAttribute("rolesPorMiembro", rolEquipoService.rolesPorMiembro(idEquipo));
        }

        return "descripcionEquipo";
    }

    @GetMapping("/equipos/nuevo")
    public String formNuevoEquipo(Model model) {
        UsuarioData usuario = comprobarUsuarioLogeado();

        model.addAttribute("usuario", usuario);
        model.addAttribute("logeado", true);
        model.addAttribute("equipoData", new EquipoData());
        return "formNuevoEquipo";
    }

    @PostMapping("/equipos/nuevo")
    public String nuevoEquipo(@ModelAttribute EquipoData equipoData,
                              @RequestParam(value="password", required=false) String password,
                              Model model, RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();

        try {
            equipoService.crearEquipo(equipoData.getNombre(), usuario.getId(),
                    equipoData.isPrivado() ? password : null);
        } catch (EquipoServiceException e) {
            model.addAttribute("usuario", usuario);
            model.addAttribute("logeado", true);
            model.addAttribute("error", e.getMessage());
            return "formNuevoEquipo";
        }
        flash.addFlashAttribute("mensaje", "Equipo creado correctamente");
        return "redirect:/equipos";
    }

    @GetMapping("/equipos/{id}/unirse")
    public String formUnirseAEquipo(@PathVariable(value="id") Long idEquipo,
                                    @RequestParam(value="volver", required=false) String volver, Model model) {
        UsuarioData usuario = comprobarUsuarioLogeado();

        EquipoData equipo;
        try {
            equipo = equipoService.recuperarEquipo(idEquipo);
        } catch (EquipoServiceException e) {
            throw new EquipoNotFoundException();
        }
        //A un equipo público se entra directamente desde el listado, sin formulario
        if (!equipo.isPrivado()) {
            return Volver.redirige(volver, "/equipos");
        }
        model.addAttribute("usuario", usuario);
        model.addAttribute("logeado", true);
        model.addAttribute("equipo", equipo);
        // Cancelar y «Solicitar acceso» vuelven a la página desde la que se abrió (ver Volver)
        model.addAttribute("volver", Volver.seguro(volver, "/equipos"));
        return "formUnirseEquipo";
    }

    @PostMapping("/equipos/{id}/unirse")
    public String unirseAEquipo(@PathVariable(value="id") Long idEquipo,
                                @RequestParam(value="password", required=false) String password,
                                @RequestParam(value="volver", required=false) String volver,
                                RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();

        try {
            equipoService.unirseAEquipo(idEquipo, usuario.getId(), password);
        } catch (EquipoServiceException e) {
            flash.addFlashAttribute("error", e.getMessage());
            // Solo se vuelve al formulario si tiene sentido reintentar la contraseña
            if (esPrivadoYSigueFuera(idEquipo, usuario.getId())) {
                if (volver != null) flash.addAttribute("volver", volver);
                return "redirect:/equipos/" + idEquipo + "/unirse";
            }
            return Volver.redirige(volver, "/equipos/" + idEquipo);
        }
        // Al unirse se entra en el equipo, venga de donde venga
        flash.addFlashAttribute("mensaje", "Te has unido al equipo correctamente");
        return "redirect:/equipos/" + idEquipo;
    }

    @PostMapping("/equipos/{id}/salir")
    public String salirDeEquipo(@PathVariable(value="id") Long idEquipo,
                                @RequestParam(value="volver", required=false) String volver, RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();

        try {
            equipoService.eliminarUsuarioDeEquipo(idEquipo, usuario.getId());
            flash.addFlashAttribute("mensaje", "Has salido del equipo correctamente");
        } catch (EquipoServiceException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        // Desde la lista de equipos se vuelve a la lista; desde el equipo, a su página
        return Volver.redirige(volver, "/equipos/" + idEquipo);
    }

    @GetMapping("/equipos/{id}/editar")
    public String formEditarEquipo(@PathVariable(value="id") Long idEquipo,
                                   @RequestParam(value="volver", required=false) String volver, Model model) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarLiderDeEquipo(idEquipo, usuario);

        EquipoData equipo;
        try {
            equipo = equipoService.recuperarEquipo(idEquipo);
        } catch (EquipoServiceException e) {
            throw new EquipoNotFoundException();
        }

        model.addAttribute("usuario", usuario);
        model.addAttribute("logeado", true);
        model.addAttribute("equipoData", equipo);
        // Adónde volver al guardar o al cancelar: la página desde la que se abrió (ver Volver)
        model.addAttribute("volver", Volver.seguro(volver, "/equipos"));
        return "formEditarEquipo";
    }

    @PostMapping("/equipos/{id}/editar")
    public String editarEquipo(@PathVariable(value="id") Long idEquipo, @ModelAttribute EquipoData equipoData,
                               @RequestParam(value="password", required=false) String password,
                               @RequestParam(value="volver", required=false) String volver,
                               Model model, RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarLiderDeEquipo(idEquipo, usuario);

        try {
            equipoService.recuperarEquipo(idEquipo);
        } catch (EquipoServiceException e) {
            throw new EquipoNotFoundException();
        }

        try {
            // El límite se comprueba antes de cambiar nada
            equipoService.compruebaLimiteEnProgreso(equipoData.getLimiteEnProgreso());
            equipoService.modificarNombreEquipo(idEquipo, equipoData.getNombre());
            equipoService.actualizarPrivacidadEquipo(idEquipo, equipoData.isPrivado(), password);
            equipoService.cambiaLimiteEnProgreso(idEquipo, equipoData.getLimiteEnProgreso());
        } catch (EquipoServiceException e) {
            equipoData.setId(idEquipo);
            model.addAttribute("usuario", usuario);
            model.addAttribute("logeado", true);
            model.addAttribute("equipoData", equipoData);
            model.addAttribute("volver", Volver.seguro(volver, "/equipos"));
            model.addAttribute("error", e.getMessage());
            return "formEditarEquipo";
        }
        flash.addFlashAttribute("mensaje", "Equipo modificado correctamente");
        return Volver.redirige(volver, "/equipos");
    }

    // Aviso antes de eliminar un equipo que tiene tareas: permite eliminarlo
    // junto con sus tareas o cancelar
    @GetMapping("/equipos/{id}/eliminar")
    public String confirmarEliminarEquipo(@PathVariable(value="id") Long idEquipo,
                                          @RequestParam(value="volver", required=false) String volver, Model model) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarLiderDeEquipo(idEquipo, usuario);

        EquipoData equipo;
        try {
            equipo = equipoService.recuperarEquipo(idEquipo);
        } catch (EquipoServiceException e) {
            throw new EquipoNotFoundException();
        }

        model.addAttribute("usuario", usuario);
        model.addAttribute("logeado", true);
        model.addAttribute("equipo", equipo);
        model.addAttribute("tareas", tareaService.allTareasEquipo(idEquipo));
        // Cancelar vuelve a la página desde la que se pidió borrar (ver Volver)
        model.addAttribute("volver", Volver.seguro(volver, "/equipos/" + idEquipo));
        return "confirmarEliminarEquipo";
    }

    // Si el equipo tiene tareas y no se ha confirmado, no se elimina:
    // se redirige al aviso. Con confirmar=true se elimina con sus tareas.
    @PostMapping("/equipos/{id}/eliminar")
    public String eliminarEquipo(@PathVariable(value="id") Long idEquipo,
                                 @RequestParam(value="confirmar", defaultValue="false") boolean confirmar,
                                 @RequestParam(value="volver", required=false) String volver,
                                 RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarLiderDeEquipo(idEquipo, usuario);

        try {
            equipoService.recuperarEquipo(idEquipo);
        } catch (EquipoServiceException e) {
            throw new EquipoNotFoundException();
        }

        if (!confirmar && !tareaService.allTareasEquipo(idEquipo).isEmpty()) {
            if (volver != null) flash.addAttribute("volver", volver);
            return "redirect:/equipos/" + idEquipo + "/eliminar";
        }

        try {
            equipoService.eliminarEquipo(idEquipo);
        } catch (EquipoServiceException e) {
            throw new EquipoNotFoundException();
        }
        flash.addFlashAttribute("mensaje", "Equipo eliminado correctamente");
        return "redirect:/equipos";
    }

    @GetMapping("/equipos/{id}/tareas/nueva")
    public String formNuevaTareaEquipo(@PathVariable(value="id") Long idEquipo,
                                       @ModelAttribute TareaData tareaData,
                                       @RequestParam(value="volver", required=false) String volver, Model model) {
        // Una tarea nueva sale «Sin prioridad» salvo que se elija una
        return pintaFormNuevaTareaEquipo(idEquipo, volver, model);
    }

    // El formulario de nueva tarea con lo que haya en tareaData: vacío, o lo escrito si falló al crearla
    private String pintaFormNuevaTareaEquipo(Long idEquipo, String volver, Model model) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        EquipoData equipo = comprobarMiembroDeEquipo(idEquipo, usuario);

        // Adónde volver al crearla o al cancelar: la vista desde la que se abrió (ver Volver)
        model.addAttribute("volver", Volver.seguro(volver, "/equipos/" + idEquipo));
        model.addAttribute("usuario", usuario);
        model.addAttribute("logeado", true);
        model.addAttribute("equipo", equipo);
        model.addAttribute("miembros", miembrosOrdenados(idEquipo));
        model.addAttribute("categorias", categoriaService.allCategoriasEquipo(idEquipo));
        model.addAttribute("prioridades", PrioridadTareaEnum.values());
        model.addAttribute("hitos", hitoService.hitosAbiertosEquipo(idEquipo));
        return "formNuevaTareaEquipo";
    }

    @PostMapping("/equipos/{id}/tareas/nueva")
    public String nuevaTareaEquipo(@PathVariable(value="id") Long idEquipo,
                                   @ModelAttribute TareaData tareaData,
                                   @RequestParam(value = "prioridad", required = false) String prioridadEnviada,
                                   @RequestParam(value="volver", required=false) String volver,
                                   Model model, RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarMiembroDeEquipo(idEquipo, usuario);

        try {
            // Las fechas y la recurrencia se comprueban antes de crear la tarea, para no crearla a medias
            tareaService.compruebaFechas(tareaData.getFechaInicio(), tareaData.getFechaFin());
            tareaService.compruebaRecurrencia(tareaData.getRecurrencia(),
                    tareaData.getFechaInicio(), tareaData.getFechaFin());
            TareaData nueva = tareaService.nuevaTareaEquipo(idEquipo, tareaData.getResponsableIds(), tareaData.getTitulo(),
                    usuario.getId());
            tareaService.asignaCategorias(nueva.getId(), tareaData.getCategoriaIds());
            tareaService.asignaHito(nueva.getId(), tareaData.getHitoId());
            // Vacía (elegida «Sin prioridad») deja la tarea sin prioridad; si no se envía, se queda la de por defecto
            if (prioridadEnviada != null) {
                tareaService.asignaPrioridad(nueva.getId(), tareaData.getPrioridad());
            }
            tareaService.asignaFechas(nueva.getId(), tareaData.getFechaInicio(), tareaData.getFechaFin());
            tareaService.asignaRecurrencia(nueva.getId(), tareaData.getRecurrencia());
            tareaService.asignaDescripcion(nueva.getId(), tareaData.getDescripcion());
        } catch (TareaServiceException e) {
            // Se vuelve a pintar el formulario con el error y con lo que se había escrito
            model.addAttribute("error", e.getMessage());
            return pintaFormNuevaTareaEquipo(idEquipo, volver, model);
        }
        flash.addFlashAttribute("mensaje", "Tarea añadida al equipo correctamente");
        return Volver.redirige(volver, "/equipos/" + idEquipo);
    }

    @GetMapping("/equipos/{id}/tareas/{idTarea}/editar")
    public String formEditarTareaEquipo(@PathVariable(value="id") Long idEquipo,
                                        @PathVariable(value="idTarea") Long idTarea,
                                        @RequestParam(value="volver", required=false) String volver, Model model) {
        comprobarMiembroDeEquipo(idEquipo, comprobarUsuarioLogeado());
        TareaData tarea = comprobarTareaDeEquipo(idEquipo, idTarea);
        model.addAttribute("tareaData", tarea);
        return pintaFormEditarTareaEquipo(idEquipo, tarea, volver, model);
    }

    // El formulario de edición con lo que haya en tareaData: la tarea, o lo escrito si falló al guardarla
    private String pintaFormEditarTareaEquipo(Long idEquipo, TareaData tarea, String volver, Model model) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        EquipoData equipo = comprobarMiembroDeEquipo(idEquipo, usuario);

        // Adónde volver al guardar o al cancelar: la vista desde la que se abrió (ver Volver)
        model.addAttribute("volver", Volver.seguro(volver, "/equipos/" + idEquipo));
        model.addAttribute("usuario", usuario);
        model.addAttribute("logeado", true);
        model.addAttribute("equipo", equipo);
        model.addAttribute("miembros", miembrosOrdenados(idEquipo));
        model.addAttribute("categorias", categoriaService.allCategoriasEquipo(idEquipo));
        model.addAttribute("prioridades", PrioridadTareaEnum.values());
        // Los hitos abiertos, y también el suyo aunque esté cerrado, para no quitárselo sin querer
        model.addAttribute("hitos", hitoService.hitosEquipo(idEquipo).stream()
                .filter(h -> !h.isCerrado() || h.getId().equals(tarea.getHitoId()))
                .collect(Collectors.toList()));
        return "formEditarTareaEquipo";
    }

    @PostMapping("/equipos/{id}/tareas/{idTarea}/editar")
    public String editarTareaEquipo(@PathVariable(value="id") Long idEquipo,
                                    @PathVariable(value="idTarea") Long idTarea,
                                    @ModelAttribute TareaData tareaData,
                                    @RequestParam(value = "prioridad", required = false) String prioridadEnviada,
                                    @RequestParam(value="volver", required=false) String volver,
                                    Model model, RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarMiembroDeEquipo(idEquipo, usuario);
        TareaData tarea = comprobarTareaDeEquipo(idEquipo, idTarea);

        try {
            // Se comprueban las fechas y la recurrencia antes de cambiar nada
            tareaService.compruebaFechas(tareaData.getFechaInicio(), tareaData.getFechaFin());
            tareaService.compruebaRecurrencia(tareaData.getRecurrencia(),
                    tareaData.getFechaInicio(), tareaData.getFechaFin());
            tareaService.modificaTareaEquipo(idTarea, tareaData.getTitulo(), tareaData.getResponsableIds());
            tareaService.asignaCategorias(idTarea, tareaData.getCategoriaIds());
            tareaService.asignaHito(idTarea, tareaData.getHitoId());
            // Vacía (elegida «Sin prioridad») la quita; si no se envía, no se toca
            if (prioridadEnviada != null) {
                tareaService.asignaPrioridad(idTarea, tareaData.getPrioridad());
            }
            tareaService.asignaFechas(idTarea, tareaData.getFechaInicio(), tareaData.getFechaFin());
            tareaService.asignaRecurrencia(idTarea, tareaData.getRecurrencia());
            tareaService.asignaDescripcion(idTarea, tareaData.getDescripcion());
        } catch (TareaServiceException e) {
            // Se vuelve a pintar el formulario con el error y con lo que se había escrito
            tareaData.setId(idTarea);
            model.addAttribute("error", e.getMessage());
            return pintaFormEditarTareaEquipo(idEquipo, tarea, volver, model);
        }
        flash.addFlashAttribute("mensaje", "Tarea modificada correctamente");
        return Volver.redirige(volver, "/equipos/" + idEquipo);
    }

    // Borra una tarea del equipo. Solo puede hacerlo un miembro del equipo. Vuelve al detalle,
    // con los mismos filtros, mostrando el aviso para deshacer el borrado.
    @PostMapping("/equipos/{id}/tareas/{idTarea}/borrar")
    public String borrarTareaDeEquipo(@PathVariable(value="id") Long idEquipo,
                                      @PathVariable(value="idTarea") Long idTarea,
                                      @RequestParam(value="categoria", required=false) Long idCategoria,
                                      @RequestParam(value="destacadas", defaultValue="false") boolean soloDestacadas,
                                      @RequestParam(value="vencidas", defaultValue="false") boolean soloVencidas,
                                      @RequestParam(value="completadas", defaultValue="false") boolean verCompletadas,
                                      @RequestParam(value="filtroEstado", required=false) EstadoTareaEnum filtroEstado,
                                      @RequestParam(value="hito", required=false) Long idHito,
                                      @RequestParam(value="buscar", required=false) String buscar,
                                      RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarMiembroDeEquipo(idEquipo, usuario);
        TareaData tarea = comprobarTareaDeEquipo(idEquipo, idTarea);

        papeleraTareas.guarda(tareaService.borraTarea(idTarea));
        flash.addFlashAttribute("tareaBorrada", tarea.getTitulo());
        añadeFiltros(flash, idCategoria, soloDestacadas, soloVencidas, verCompletadas, filtroEstado, idHito, buscar);
        return "redirect:/equipos/" + idEquipo;
    }

    // Deshace el último borrado de una tarea de este equipo (botón Deshacer o Ctrl+Z / ⌘+Z).
    // Solo puede hacerlo un miembro del equipo.
    @PostMapping("/equipos/{id}/tareas/deshacer-borrado")
    public String deshacerBorradoTareaEquipo(@PathVariable(value="id") Long idEquipo,
                                             @RequestParam(value="categoria", required=false) Long idCategoria,
                                             @RequestParam(value="destacadas", defaultValue="false") boolean soloDestacadas,
                                             @RequestParam(value="vencidas", defaultValue="false") boolean soloVencidas,
                                             @RequestParam(value="completadas", defaultValue="false") boolean verCompletadas,
                                             @RequestParam(value="filtroEstado", required=false) EstadoTareaEnum filtroEstado,
                                             @RequestParam(value="hito", required=false) Long idHito,
                                             @RequestParam(value="buscar", required=false) String buscar,
                                             RedirectAttributes redirect) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarMiembroDeEquipo(idEquipo, usuario);

        Optional<TareaData> borrada = papeleraTareas.sacaUltimaDeEquipo(idEquipo);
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
        añadeFiltros(redirect, idCategoria, soloDestacadas, soloVencidas, verCompletadas, filtroEstado, idHito, buscar);
        return "redirect:/equipos/" + idEquipo;
    }

    // URL del detalle con los filtros activos indicados (sin la búsqueda): la del enlace Quitar búsqueda
    private String urlListado(String ruta, Long idCategoria, boolean soloDestacadas, boolean soloVencidas,
                              boolean verCompletadas,
                              EstadoTareaEnum estado, Long idHito) {
        UriComponentsBuilder url = UriComponentsBuilder.fromPath(ruta);
        if (idHito != null) {
            url.queryParam("hito", idHito);
        }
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

    // Añade a la redirección los filtros activos del detalle, para volver a él tal como estaba.
    // El filtro de estado llega de los formularios como filtroEstado (para no chocar con el
    // estado nuevo de la tarea) y vuelve a la ficha como estado, que es como la lee la ficha.
    private void añadeFiltros(RedirectAttributes redirect, Long idCategoria, boolean soloDestacadas,
                              boolean soloVencidas, boolean verCompletadas, EstadoTareaEnum filtroEstado, Long idHito, String buscar) {
        if (idCategoria != null) {
            redirect.addAttribute("categoria", idCategoria);
        }
        if (idHito != null) {
            redirect.addAttribute("hito", idHito);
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

    // Un miembro se asigna a sí mismo una tarea del equipo que estaba sin asignar
    @PostMapping("/equipos/{id}/tareas/{idTarea}/asignarme")
    public String asignarmeTareaEquipo(@PathVariable(value="id") Long idEquipo,
                                       @PathVariable(value="idTarea") Long idTarea,
                                       @RequestParam(value="volver", required=false) String volver,
                                   RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarMiembroDeEquipo(idEquipo, usuario);
        TareaData tarea = comprobarTareaDeEquipo(idEquipo, idTarea);

        try {
            // Se añade a los responsables que ya tuviera
            tareaService.anadeResponsable(idTarea, usuario.getId());
            flash.addFlashAttribute("mensaje", "Te has asignado la tarea");
        } catch (TareaServiceException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return Volver.redirige(volver, "/equipos/" + idEquipo);
    }

    // Un miembro marca o desmarca una tarea del equipo como destacada. La estrella es
    // de la tarea, así que la ven igual todos los miembros. Vuelve con los mismos filtros.
    @PostMapping("/equipos/{id}/tareas/{idTarea}/destacada")
    public String cambiaDestacadaTareaEquipo(@PathVariable(value="id") Long idEquipo,
                                             @PathVariable(value="idTarea") Long idTarea,
                                             @RequestParam boolean destacada,
                                             @RequestParam(value="categoria", required=false) Long idCategoria,
                                             @RequestParam(value="destacadas", defaultValue="false") boolean soloDestacadas,
                                             @RequestParam(value="vencidas", defaultValue="false") boolean soloVencidas,
                                             @RequestParam(value="completadas", defaultValue="false") boolean verCompletadas,
                                             @RequestParam(value="filtroEstado", required=false) EstadoTareaEnum filtroEstado,
                                             @RequestParam(value="hito", required=false) Long idHito,
                                             @RequestParam(value="buscar", required=false) String buscar,
                                             RedirectAttributes redirect) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarMiembroDeEquipo(idEquipo, usuario);
        comprobarTareaDeEquipo(idEquipo, idTarea);

        tareaService.cambiaDestacada(idTarea, destacada);
        añadeFiltros(redirect, idCategoria, soloDestacadas, soloVencidas, verCompletadas, filtroEstado, idHito, buscar);
        return "redirect:/equipos/" + idEquipo;
    }

    // Cambia el estado de una tarea del equipo y vuelve a la ficha del equipo con los mismos filtros.
    // Cualquier miembro del equipo puede hacerlo, aunque no sea el responsable de la tarea.
    @PostMapping("/equipos/{id}/tareas/{idTarea}/estado")
    public String cambiaEstadoTareaEquipo(@PathVariable(value="id") Long idEquipo,
                                          @PathVariable(value="idTarea") Long idTarea,
                                          @RequestParam EstadoTareaEnum estado,
                                          @RequestParam(value="categoria", required=false) Long idCategoria,
                                          @RequestParam(value="destacadas", defaultValue="false") boolean soloDestacadas,
                                          @RequestParam(value="vencidas", defaultValue="false") boolean soloVencidas,
                                          @RequestParam(value="completadas", defaultValue="false") boolean verCompletadas,
                                          @RequestParam(value="filtroEstado", required=false) EstadoTareaEnum filtroEstado,
                                          @RequestParam(value="hito", required=false) Long idHito,
                                          @RequestParam(value="buscar", required=false) String buscar,
                                          RedirectAttributes redirect) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarMiembroDeEquipo(idEquipo, usuario);
        comprobarTareaDeEquipo(idEquipo, idTarea);

        TareaData antes = tareaService.findById(idTarea);
        TareaData despues = tareaService.cambiaEstadoTarea(idTarea, estado, usuario.getId());
        String repeticion = TareaController.mensajeSiguienteRepeticion(antes, despues);
        if (repeticion != null) {
            redirect.addFlashAttribute("mensaje", repeticion);
        }
        if (estado == EstadoTareaEnum.IN_PROGRESS && antes.getEstado() != EstadoTareaEnum.IN_PROGRESS) {
            String aviso = equipoService.avisoLimiteEnProgreso(idEquipo);
            if (aviso != null) {
                redirect.addFlashAttribute("aviso", aviso);
            }
        }
        añadeFiltros(redirect, idCategoria, soloDestacadas, soloVencidas, verCompletadas, filtroEstado, idHito, buscar);
        return "redirect:/equipos/" + idEquipo;
    }

    // Calendario mensual de las tareas del equipo con fechas (asignadas y sin asignar).
    // Solo para miembros (401 si no lo es, 404 si el equipo no existe). Sin mes, el mes actual.
    @GetMapping("/equipos/{id}/calendario")
    public String calendarioEquipo(@PathVariable(value="id") Long idEquipo,
                                   @RequestParam(value="mes", required=false) YearMonth mes,
                                   Model model) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        EquipoData equipo = comprobarMiembroDeEquipo(idEquipo, usuario);

        LocalDate hoy = LocalDate.now();
        YearMonth mesMostrado = mes != null ? mes : YearMonth.from(hoy);
        List<TareaData> tareas = tareaService.tareasEquipoEnPeriodo(idEquipo,
                CalendarioMes.primerDiaVisible(mesMostrado), CalendarioMes.ultimoDiaVisible(mesMostrado));
        model.addAttribute("usuario", usuario);
        model.addAttribute("calendario", new CalendarioMes(mesMostrado, hoy, tareas));
        model.addAttribute("titulo", "Calendario del equipo");
        model.addAttribute("subtitulo", "Tareas del equipo " + equipo.getNombre());
        model.addAttribute("urlCalendario", "/equipos/" + idEquipo + "/calendario");
        model.addAttribute("urlLista", "/equipos/" + idEquipo);
        // Al pulsar una tarea se abre su formulario de edición: /equipos/{id}/tareas/{idTarea}/editar
        model.addAttribute("urlTareas", "/equipos/" + idEquipo + "/tareas/");
        return "calendario";
    }

    // Tablero de reparto: una columna por miembro (primero el usuario logeado) más «Sin asignar»,
    // para reasignar las tareas del equipo arrastrándolas o con el menú «Mover a…».
    // Con conTareas=true solo se muestran las columnas de los miembros que tienen alguna tarea.
    // Las tareas completadas no salen salvo con completadas=true. Las descartadas no salen
    // nunca: no son trabajo de nadie.
    @GetMapping("/equipos/{id}/reparto")
    public String repartoEquipo(@PathVariable(value="id") Long idEquipo,
                                @RequestParam(value="categoria", required=false) Long idCategoria,
                                @RequestParam(value="destacadas", defaultValue="false") boolean soloDestacadas,
                                @RequestParam(value="conTareas", defaultValue="false") boolean conTareas,
                                @RequestParam(value="completadas", defaultValue="false") boolean verCompletadas,
                                @RequestParam(value="hito", required=false) Long idHito,
                                Model model) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        EquipoData equipo = comprobarMiembroDeEquipo(idEquipo, usuario);

        List<TareaData> tareas = filtraPorHito(tareaService.allTareasEquipo(idEquipo, idCategoria, soloDestacadas,
                verCompletadas), idHito)
                .stream().filter(t -> t.getEstado() != EstadoTareaEnum.DESCARTADA).collect(Collectors.toList());
        Map<Long, List<TareaData>> porMiembro = porResponsable(tareas);

        List<UsuarioData> miembros = equipoService.usuariosEquipo(idEquipo);
        miembros.sort(Comparator.comparing((UsuarioData m) -> !m.getId().equals(usuario.getId()))
                .thenComparing(m -> m.getNombre() != null ? m.getNombre() : m.getEmail(),
                        String.CASE_INSENSITIVE_ORDER));

        // Todos los miembros, para la tira de avatares y el menú «Mover a…»
        List<ColumnaReparto> columnasMiembros = miembros.stream()
                .map(m -> ColumnaReparto.deMiembro(m, m.getId().equals(usuario.getId()),
                        porMiembro.getOrDefault(m.getId(), Collections.emptyList())))
                .collect(Collectors.toList());

        ColumnaReparto sinAsignar = ColumnaReparto.sinAsignar(tareas.stream()
                .filter(TareaData::isSinAsignar)
                .collect(Collectors.toList()));

        List<ColumnaReparto> columnas = new ArrayList<>();
        columnas.add(sinAsignar);
        columnasMiembros.stream()
                .filter(c -> !conTareas || !c.getTareas().isEmpty())
                .forEach(columnas::add);
        // Después, una columna por cada assignee de GitHub que no es del equipo (siempre tienen tareas)
        porResponsableDeGitHub(tareas).forEach((login, suyas) -> columnas.add(ColumnaReparto.deGitHub(login, suyas)));

        List<ColumnaReparto> destinos = new ArrayList<>();
        destinos.add(sinAsignar);
        destinos.addAll(columnasMiembros);

        model.addAttribute("usuario", usuario);
        model.addAttribute("logeado", true);
        model.addAttribute("equipo", equipo);
        model.addAttribute("columnas", columnas);
        model.addAttribute("miembrosReparto", columnasMiembros);
        model.addAttribute("destinos", destinos);
        model.addAttribute("numTareas", tareas.size());
        model.addAttribute("categorias", categoriaService.allCategoriasEquipo(idEquipo));
        model.addAttribute("categoriaSeleccionada", idCategoria);
        model.addAttribute("soloDestacadas", soloDestacadas);
        model.addAttribute("conTareas", conTareas);
        model.addAttribute("verCompletadas", verCompletadas);
        model.addAttribute("hitos", hitoService.hitosEquipo(idEquipo));
        model.addAttribute("hitoSeleccionado", idHito);
        return "repartoEquipo";
    }


    // Solo las tareas de ese hito (sin hito elegido, todas)
    private static List<TareaData> filtraPorHito(List<TareaData> tareas, Long idHito) {
        if (idHito == null) {
            return tareas;
        }
        return tareas.stream().filter(t -> idHito.equals(t.getHitoId())).collect(Collectors.toList());
    }

    // Las tareas agrupadas por cada uno de sus responsables: una tarea compartida sale en todos
    private static Map<Long, List<TareaData>> porResponsable(List<TareaData> tareas) {
        Map<Long, List<TareaData>> porMiembro = new HashMap<>();
        for (TareaData tarea : tareas) {
            for (Long idResponsable : tarea.getResponsableIds()) {
                porMiembro.computeIfAbsent(idResponsable, id -> new ArrayList<>()).add(tarea);
            }
        }
        return porMiembro;
    }

    // Las tareas agrupadas por cada assignee de GitHub que no es del equipo, por orden alfabético
    private static Map<String, List<TareaData>> porResponsableDeGitHub(List<TareaData> tareas) {
        Map<String, List<TareaData>> porLogin = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (TareaData tarea : tareas) {
            for (String login : tarea.getGithubAjenos()) {
                porLogin.computeIfAbsent(login, l -> new ArrayList<>()).add(tarea);
            }
        }
        return porLogin;
    }

    // Lo que hace arrastrar una tarjeta del reparto, o el menú «Mover a…»: quita al responsable de
    // la columna de origen (desde; vacío si es «Sin asignar») y pone al de la de destino (usuarioId;
    // vacío para «Sin asignar»). Los demás responsables se quedan. El aviso tiene Deshacer, que
    // vuelve a poner los responsables de antes. Vuelve al reparto con los mismos filtros.
    @PostMapping("/equipos/{id}/tareas/{idTarea}/responsable")
    public String cambiarResponsableTareaEquipo(@PathVariable(value="id") Long idEquipo,
                                                @PathVariable(value="idTarea") Long idTarea,
                                                @RequestParam(value="desde", required=false) Long desde,
                                                @RequestParam(value="usuarioId", required=false) Long hacia,
                                                @RequestParam(value="desdeGitHub", required=false) String desdeGitHub,
                                                @ModelAttribute FiltrosReparto filtros,
                                                RedirectAttributes redirect) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarMiembroDeEquipo(idEquipo, usuario);
        TareaData tarea = comprobarTareaDeEquipo(idEquipo, idTarea);

        if (desdeGitHub != null && !desdeGitHub.isBlank()) {
            // Desde la columna de un @usuario de GitHub que no es del equipo: se le quita a él
            try {
                if (hacia != null) {
                    tareaService.anadeResponsable(idTarea, hacia);
                }
                TareaData cambiada = tareaService.quitaResponsableGitHub(idTarea, desdeGitHub);
                String titulo = "«" + tarea.getTitulo() + "»";
                redirect.addFlashAttribute("mensaje", hacia != null ? titulo + " asignada a " + nombreDe(hacia)
                        : cambiada.isSinAsignar() ? titulo + " queda sin asignar" : titulo + " ya no es de @" + desdeGitHub);
                avisoDeshacer(redirect, tarea);
            } catch (TareaServiceException e) {
                redirect.addFlashAttribute("error", "No se ha podido reasignar la tarea: " + e.getMessage());
            }
        } else if (!Objects.equals(desde, hacia)) {
            try {
                TareaData cambiada = tareaService.cambiaResponsable(idTarea, desde, hacia);
                String titulo = "«" + tarea.getTitulo() + "»";
                if (hacia != null) {
                    redirect.addFlashAttribute("mensaje", titulo + " asignada a " + nombreDe(hacia));
                } else if (cambiada.isSinAsignar()) {
                    redirect.addFlashAttribute("mensaje", titulo + " queda sin asignar");
                } else {
                    redirect.addFlashAttribute("mensaje", titulo + " ya no es de " + nombreDe(desde));
                }
                avisoDeshacer(redirect, tarea);
            } catch (TareaServiceException e) {
                redirect.addFlashAttribute("error", "No se ha podido reasignar la tarea: " + e.getMessage());
            }
        }
        return filtros.redirige(idEquipo, redirect);
    }

    // Menú «Añadir a…» de una tarjeta del reparto: añade un responsable sin quitar a los demás
    @PostMapping("/equipos/{id}/tareas/{idTarea}/responsables/anadir")
    public String anadirResponsableTareaEquipo(@PathVariable(value="id") Long idEquipo,
                                               @PathVariable(value="idTarea") Long idTarea,
                                               @RequestParam(value="usuarioId") Long idUsuario,
                                               @ModelAttribute FiltrosReparto filtros,
                                               RedirectAttributes redirect) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarMiembroDeEquipo(idEquipo, usuario);
        TareaData tarea = comprobarTareaDeEquipo(idEquipo, idTarea);

        try {
            tareaService.anadeResponsable(idTarea, idUsuario);
            redirect.addFlashAttribute("mensaje", nombreDe(idUsuario) + " también se encarga de «"
                    + tarea.getTitulo() + "»");
            avisoDeshacer(redirect, tarea);
        } catch (TareaServiceException e) {
            redirect.addFlashAttribute("error", "No se ha podido añadir el responsable: " + e.getMessage());
        }
        return filtros.redirige(idEquipo, redirect);
    }

    // Menú «Quitar a…» de una tarjeta del reparto: quita a uno de sus responsables
    @PostMapping("/equipos/{id}/tareas/{idTarea}/responsables/quitar")
    public String quitarResponsableTareaEquipo(@PathVariable(value="id") Long idEquipo,
                                               @PathVariable(value="idTarea") Long idTarea,
                                               @RequestParam(value="usuarioId") Long idUsuario,
                                               @ModelAttribute FiltrosReparto filtros,
                                               RedirectAttributes redirect) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarMiembroDeEquipo(idEquipo, usuario);
        TareaData tarea = comprobarTareaDeEquipo(idEquipo, idTarea);

        try {
            TareaData cambiada = tareaService.quitaResponsable(idTarea, idUsuario);
            String titulo = "«" + tarea.getTitulo() + "»";
            redirect.addFlashAttribute("mensaje", cambiada.isSinAsignar() ? titulo + " queda sin asignar"
                    : titulo + " ya no es de " + nombreDe(idUsuario));
            avisoDeshacer(redirect, tarea);
        } catch (TareaServiceException e) {
            redirect.addFlashAttribute("error", "No se ha podido quitar el responsable: " + e.getMessage());
        }
        return filtros.redirige(idEquipo, redirect);
    }

    // Menú «Quitar a…» de una tarjeta del reparto: quita a un @usuario de GitHub que no es del equipo
    @PostMapping("/equipos/{id}/tareas/{idTarea}/responsables/quitar-github")
    public String quitarResponsableGitHubTareaEquipo(@PathVariable(value="id") Long idEquipo,
                                                     @PathVariable(value="idTarea") Long idTarea,
                                                     @RequestParam(value="githubLogin") String login,
                                                     @ModelAttribute FiltrosReparto filtros,
                                                     RedirectAttributes redirect) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarMiembroDeEquipo(idEquipo, usuario);
        TareaData tarea = comprobarTareaDeEquipo(idEquipo, idTarea);

        TareaData cambiada = tareaService.quitaResponsableGitHub(idTarea, login);
        String titulo = "«" + tarea.getTitulo() + "»";
        redirect.addFlashAttribute("mensaje", cambiada.isSinAsignar() ? titulo + " queda sin asignar (ya no es de @" + login + ")"
                : titulo + " ya no es de @" + login);
        avisoDeshacer(redirect, tarea);
        return filtros.redirige(idEquipo, redirect);
    }

    // Pone exactamente estos responsables (ninguno: sin asignar). Lo usa el botón Deshacer del aviso.
    @PostMapping("/equipos/{id}/tareas/{idTarea}/responsables")
    public String ponerResponsablesTareaEquipo(@PathVariable(value="id") Long idEquipo,
                                               @PathVariable(value="idTarea") Long idTarea,
                                               @RequestParam(value="usuarioIds", required=false) List<Long> idsUsuarios,
                                               @RequestParam(value="githubLogins", required=false) List<String> logins,
                                               @ModelAttribute FiltrosReparto filtros,
                                               RedirectAttributes redirect) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarMiembroDeEquipo(idEquipo, usuario);
        TareaData tarea = comprobarTareaDeEquipo(idEquipo, idTarea);

        try {
            tareaService.asignaResponsables(idTarea, idsUsuarios);
            tareaService.ponResponsablesGitHub(idTarea, logins);
            redirect.addFlashAttribute("mensaje", "Se ha deshecho el cambio en «" + tarea.getTitulo() + "»");
        } catch (TareaServiceException e) {
            redirect.addFlashAttribute("error", "No se ha podido deshacer: " + e.getMessage());
        }
        return filtros.redirige(idEquipo, redirect);
    }

    // Guarda en el flash lo que necesita el botón Deshacer: la tarea y sus responsables de antes
    private static void avisoDeshacer(RedirectAttributes redirect, TareaData antes) {
        redirect.addFlashAttribute("deshacerTareaId", antes.getId());
        redirect.addFlashAttribute("deshacerResponsableIds", new ArrayList<>(antes.getResponsableIds()));
        redirect.addFlashAttribute("deshacerGithubLogins", new ArrayList<>(antes.getGithubAjenos()));
    }

    // El nombre de un usuario, o su email si no tiene
    private String nombreDe(Long idUsuario) {
        UsuarioData u = usuarioService.findById(idUsuario);
        return u.getNombre() != null && !u.getNombre().isBlank() ? u.getNombre() : u.getEmail();
    }

    // Filtros del reparto que acompañan a cada cambio, para volver con los mismos
    public static class FiltrosReparto {
        private Long categoria;
        private boolean destacadas;
        private boolean conTareas;
        private boolean completadas;
        private Long hito;

        public Long getHito() { return hito; }
        public void setHito(Long hito) { this.hito = hito; }
        public Long getCategoria() { return categoria; }
        public void setCategoria(Long categoria) { this.categoria = categoria; }
        public boolean isDestacadas() { return destacadas; }
        public void setDestacadas(boolean destacadas) { this.destacadas = destacadas; }
        public boolean isConTareas() { return conTareas; }
        public void setConTareas(boolean conTareas) { this.conTareas = conTareas; }
        public boolean isCompletadas() { return completadas; }
        public void setCompletadas(boolean completadas) { this.completadas = completadas; }

        String redirige(Long idEquipo, RedirectAttributes redirect) {
            if (categoria != null) {
                redirect.addAttribute("categoria", categoria);
            }
            if (destacadas) {
                redirect.addAttribute("destacadas", true);
            }
            if (conTareas) {
                redirect.addAttribute("conTareas", true);
            }
            if (completadas) {
                redirect.addAttribute("completadas", true);
            }
            if (hito != null) {
                redirect.addAttribute("hito", hito);
            }
            return "redirect:/equipos/" + idEquipo + "/reparto";
        }
    }

    // El líder expulsa a un miembro del equipo
    @PostMapping("/equipos/{id}/miembros/{idUsuario}/expulsar")
    public String expulsarMiembro(@PathVariable(value="id") Long idEquipo,
                                  @PathVariable(value="idUsuario") Long idUsuario,
                                  @RequestParam(value="volver", required=false) String volver,
                                   RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarLiderDeEquipo(idEquipo, usuario);

        try {
            equipoService.eliminarUsuarioDeEquipo(idEquipo, idUsuario);
            flash.addFlashAttribute("mensaje", "Miembro expulsado del equipo");
        } catch (EquipoServiceException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return Volver.redirige(volver, "/equipos/" + idEquipo);
    }

    // El líder cede el liderazgo a otro miembro
    @PostMapping("/equipos/{id}/miembros/{idUsuario}/lider")
    public String cederLiderazgo(@PathVariable(value="id") Long idEquipo,
                                 @PathVariable(value="idUsuario") Long idUsuario,
                                 @RequestParam(value="volver", required=false) String volver,
                                   RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarLiderDeEquipo(idEquipo, usuario);

        try {
            equipoService.cambiarAdministrador(idEquipo, idUsuario);
            flash.addFlashAttribute("mensaje", "Liderazgo cedido correctamente");
        } catch (EquipoServiceException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return Volver.redirige(volver, "/equipos/" + idEquipo);
    }

    @PostMapping("/equipos/{id}/roles/nuevo")
    public String nuevoRol(@PathVariable(value="id") Long idEquipo,
                           @RequestParam("nombre") String nombre, @RequestParam(value="volver", required=false) String volver,
                                   RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarLiderDeEquipo(idEquipo, usuario);

        try {
            rolEquipoService.crearRol(idEquipo, nombre);
        } catch (RolEquipoServiceException e) {
            flash.addFlashAttribute("error", e.getMessage());
            if (volver != null) flash.addAttribute("volver", volver);
            return "redirect:/equipos/" + idEquipo + "/roles/nuevo";
        }
        //flash.addFlashAttribute("mensaje", "Rol creado correctamente");
        return Volver.redirige(volver, "/equipos/" + idEquipo);
    }

    @PostMapping("/equipos/{id}/roles/{idRol}/renombrar")
    public String renombrarRol(@PathVariable(value="id") Long idEquipo,
                               @PathVariable(value="idRol") Long idRol,
                               @RequestParam("nombre") String nombre, RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarLiderDeEquipo(idEquipo, usuario);
        comprobarRolDelEquipo(idEquipo, idRol);

        try {
            rolEquipoService.renombrarRol(idRol, nombre);
            flash.addFlashAttribute("mensaje", "Rol modificado correctamente");
        } catch (RolEquipoServiceException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/equipos/" + idEquipo;
    }

    @PostMapping("/equipos/{id}/roles/{idRol}/borrar")
    public String borrarRol(@PathVariable(value="id") Long idEquipo,
                            @PathVariable(value="idRol") Long idRol, @RequestParam(value="volver", required=false) String volver,
                                   RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarLiderDeEquipo(idEquipo, usuario);
        comprobarRolDelEquipo(idEquipo, idRol);

        rolEquipoService.eliminarRol(idRol);
        flash.addFlashAttribute("mensaje", "Rol borrado correctamente");
        return Volver.redirige(volver, "/equipos/" + idEquipo);
    }

    @PostMapping("/equipos/{id}/roles/{idRol}/asignar")
    public String asignarRol(@PathVariable(value="id") Long idEquipo,
                             @PathVariable(value="idRol") Long idRol,
                             @RequestParam("usuarioId") Long idUsuario, @RequestParam(value="volver", required=false) String volver,
                                   RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarLiderDeEquipo(idEquipo, usuario);
        comprobarRolDelEquipo(idEquipo, idRol);

        try {
            rolEquipoService.asignarRol(idRol, idUsuario);
            flash.addFlashAttribute("mensaje", "Rol asignado correctamente");
        } catch (RolEquipoServiceException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return Volver.redirige(volver, "/equipos/" + idEquipo);
    }

    @PostMapping("/equipos/{id}/roles/{idRol}/quitar")
    public String quitarRol(@PathVariable(value="id") Long idEquipo,
                            @PathVariable(value="idRol") Long idRol,
                            @RequestParam("usuarioId") Long idUsuario, @RequestParam(value="volver", required=false) String volver,
                                   RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarLiderDeEquipo(idEquipo, usuario);
        comprobarRolDelEquipo(idEquipo, idRol);

        rolEquipoService.quitarRol(idRol, idUsuario);
        flash.addFlashAttribute("mensaje", "Rol quitado correctamente");
        return Volver.redirige(volver, "/equipos/" + idEquipo);
    }

    @GetMapping("/equipos/{id}/roles/nuevo")
    public String formNuevoRol(@PathVariable(value="id") Long idEquipo,
                               @RequestParam(value="volver", required=false) String volver, Model model) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        EquipoData equipo = comprobarLiderDeEquipo(idEquipo, usuario);

        model.addAttribute("usuario", usuario);
        model.addAttribute("logeado", true);
        model.addAttribute("equipo", equipo);
        model.addAttribute("volver", Volver.seguro(volver, "/equipos/" + idEquipo));
        return "formNuevoRolEquipo";
    }

    @GetMapping("/equipos/{id}/roles/{idRol}/editar")
    public String formEditarRol(@PathVariable(value="id") Long idEquipo,
                                @PathVariable(value="idRol") Long idRol,
                                @RequestParam(value="volver", required=false) String volver, Model model) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        EquipoData equipo = comprobarLiderDeEquipo(idEquipo, usuario);

        RolEquipoData rol = rolEquipoService.rolesEquipo(idEquipo).stream()
                .filter(r -> r.getId().equals(idRol))
                .findFirst()
                .orElseThrow(EquipoNotFoundException::new);

        model.addAttribute("usuario", usuario);
        model.addAttribute("logeado", true);
        model.addAttribute("equipo", equipo);
        model.addAttribute("rol", rol);
        model.addAttribute("volver", Volver.seguro(volver, "/equipos/" + idEquipo));
        return "formEditarRolEquipo";
    }

    @PostMapping("/equipos/{id}/roles/{idRol}/editar")
    public String editarRol(@PathVariable(value="id") Long idEquipo,
                            @PathVariable(value="idRol") Long idRol,
                            @RequestParam("nombre") String nombre, @RequestParam(value="volver", required=false) String volver,
                                   RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarLiderDeEquipo(idEquipo, usuario);
        comprobarRolDelEquipo(idEquipo, idRol);

        try {
            rolEquipoService.renombrarRol(idRol, nombre);
        } catch (RolEquipoServiceException e) {
            flash.addFlashAttribute("error", e.getMessage());
            if (volver != null) flash.addAttribute("volver", volver);
            return "redirect:/equipos/" + idEquipo + "/roles/" + idRol + "/editar";
        }
        flash.addFlashAttribute("mensaje", "Rol modificado correctamente");
        return Volver.redirige(volver, "/equipos/" + idEquipo);
    }

    // Un usuario pide al líder que le deje entrar en un equipo privado
    @PostMapping("/equipos/{id}/solicitar")
    public String solicitarAcceso(@PathVariable(value="id") Long idEquipo,
                                  @RequestParam(value="volver", required=false) String volver, RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();

        try {
            solicitudEquipoService.solicitarAcceso(idEquipo, usuario.getId());
            flash.addFlashAttribute("mensaje", "Solicitud enviada al líder del equipo");
        } catch (SolicitudEquipoServiceException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return Volver.redirige(volver, "/equipos");
    }

    @PostMapping("/equipos/{id}/solicitudes/{idSolicitud}/aceptar")
    public String aceptarSolicitud(@PathVariable(value="id") Long idEquipo,
                                   @PathVariable(value="idSolicitud") Long idSolicitud,
                                   @RequestParam(value="volver", required=false) String volver,
                                   RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarLiderDeEquipo(idEquipo, usuario);
        comprobarSolicitudDelEquipo(idEquipo, idSolicitud);

        try {
            solicitudEquipoService.aceptarSolicitud(idSolicitud);
            flash.addFlashAttribute("mensaje", "Solicitud aceptada, ya es miembro del equipo");
        } catch (SolicitudEquipoServiceException | EquipoServiceException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return Volver.redirige(volver, "/equipos/" + idEquipo);
    }

    @PostMapping("/equipos/{id}/solicitudes/{idSolicitud}/rechazar")
    public String rechazarSolicitud(@PathVariable(value="id") Long idEquipo,
                                    @PathVariable(value="idSolicitud") Long idSolicitud,
                                    @RequestParam(value="volver", required=false) String volver,
                                   RedirectAttributes flash) {
        UsuarioData usuario = comprobarUsuarioLogeado();
        comprobarLiderDeEquipo(idEquipo, usuario);
        comprobarSolicitudDelEquipo(idEquipo, idSolicitud);

        try {
            solicitudEquipoService.rechazarSolicitud(idSolicitud);
            flash.addFlashAttribute("mensaje", "Solicitud rechazada");
        } catch (SolicitudEquipoServiceException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return Volver.redirige(volver, "/equipos/" + idEquipo);
    }
}



