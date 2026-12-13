package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.config.Mensajes;
import madstodolist.controller.exception.EquipoNotFoundException;
import madstodolist.controller.exception.TareaNotFoundException;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.controller.exception.UsuarioNoMiembroEquipoException;
import madstodolist.dto.ColumnaEstado;
import madstodolist.dto.Cronograma;
import madstodolist.dto.HitoData;
import madstodolist.dto.EquipoData;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.service.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

// Pestaña «Estados» del equipo: un kanban con una columna por estado, como el tablero de
// GitHub Projects. Arrastrar una tarjeta (o el menú «Mover a…») cambia su estado, con Deshacer.
// Las descartadas solo salen con descartadas=true.
@Controller
public class EstadosController {

    @Autowired
    TareaService tareaService;

    @Autowired
    EquipoService equipoService;

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    CategoriaService categoriaService;

    @Autowired
    HitoService hitoService;

    @Autowired
    ManagerUserSession managerUserSession;

    @Autowired
    madstodolist.authentication.PapeleraTareas papeleraTareas;

    @Autowired
    Mensajes mensajes;

    // Filtros de la vista de estados, que se conservan al mover una tarjeta
    public static class FiltrosEstados {
        private Long categoria;
        private Long responsable;
        private Long hito;
        private boolean destacadas;
        private boolean vencidas;
        private boolean descartadas;
        // Texto del título o de la descripción, como el buscador de Mis tareas
        private String buscar;

        public Long getCategoria() { return categoria; }
        public void setCategoria(Long categoria) { this.categoria = categoria; }
        public Long getResponsable() { return responsable; }
        public void setResponsable(Long responsable) { this.responsable = responsable; }
        public Long getHito() { return hito; }
        public void setHito(Long hito) { this.hito = hito; }
        public boolean isDestacadas() { return destacadas; }
        public void setDestacadas(boolean destacadas) { this.destacadas = destacadas; }
        public boolean isVencidas() { return vencidas; }
        public void setVencidas(boolean vencidas) { this.vencidas = vencidas; }
        public boolean isDescartadas() { return descartadas; }
        public void setDescartadas(boolean descartadas) { this.descartadas = descartadas; }
        public String getBuscar() { return buscar; }
        public void setBuscar(String buscar) { this.buscar = buscar == null || buscar.isBlank() ? null : buscar.trim(); }

        boolean deja(TareaData t) {
            return (responsable == null || t.getResponsableIds().contains(responsable))
                    && (hito == null || hito.equals(t.getHitoId()))
                    && (descartadas || t.getEstado() != EstadoTareaEnum.DESCARTADA)
                    && (!vencidas || t.isVencida())
                    && TareaService.coincideTexto(t, buscar);
        }

        // Los filtros activos como query (sin «?»), en el mismo orden que redirige; vacía si no hay ninguno
        String query() {
            UriComponentsBuilder url = UriComponentsBuilder.newInstance();
            if (categoria != null) url.queryParam("categoria", categoria);
            if (responsable != null) url.queryParam("responsable", responsable);
            if (hito != null) url.queryParam("hito", hito);
            if (destacadas) url.queryParam("destacadas", true);
            if (vencidas) url.queryParam("vencidas", true);
            if (descartadas) url.queryParam("descartadas", true);
            if (buscar != null) url.queryParam("buscar", buscar);
            String query = url.build().encode().getQuery();
            return query == null ? "" : query;
        }

        String redirige(Long idEquipo, RedirectAttributes redirect) {
            if (categoria != null) redirect.addAttribute("categoria", categoria);
            if (responsable != null) redirect.addAttribute("responsable", responsable);
            if (hito != null) redirect.addAttribute("hito", hito);
            if (destacadas) redirect.addAttribute("destacadas", true);
            if (vencidas) redirect.addAttribute("vencidas", true);
            if (descartadas) redirect.addAttribute("descartadas", true);
            if (buscar != null) redirect.addAttribute("buscar", buscar);
            return "redirect:/equipos/" + idEquipo + "/estados";
        }
    }

    private UsuarioData comprobarMiembro(Long idEquipo, Model model) {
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
        return usuario;
    }

    // Filtros de Estados de cada equipo (id del equipo → query), recordados en la sesión
    static final String FILTROS_SESION = "filtrosEstados";

    @SuppressWarnings("unchecked")
    private static Map<Long, String> filtrosRecordados(HttpSession session) {
        Map<Long, String> filtros = (Map<Long, String>) session.getAttribute(FILTROS_SESION);
        if (filtros == null) {
            filtros = new HashMap<>();
            session.setAttribute(FILTROS_SESION, filtros);
        }
        return filtros;
    }

    // Estados recuerda los filtros de cada equipo: al volver sin filtros en la URL (desde otra pestaña,
    // el menú o tras guardar una tarea) se redirige con los últimos que se pusieron. Con ?quitar=true
    // se olvidan; al filtrar se guardan (y si no queda ninguno, se olvidan)
    @GetMapping("/equipos/{id}/estados")
    public String estadosEquipo(@PathVariable("id") Long idEquipo, @ModelAttribute("filtros") FiltrosEstados filtros,
                                @RequestParam(value = "quitar", defaultValue = "false") boolean quitar,
                                HttpServletRequest request, HttpSession session, Model model,
                                RedirectAttributes redirect) {
        comprobarMiembro(idEquipo, model);

        Map<Long, String> recordados = filtrosRecordados(session);
        String query = filtros.query();
        if (quitar) {
            recordados.remove(idEquipo);
        } else if (request.getParameterMap().isEmpty()) {
            String guardada = recordados.get(idEquipo);
            if (guardada != null) {
                // Sin perder el aviso de la acción anterior (p. ej., «Tarea creada correctamente»)
                FlashReenvio.reenvia(request, redirect);
                return "redirect:/equipos/" + idEquipo + "/estados?" + guardada;
            }
        } else if (query.isEmpty()) {
            recordados.remove(idEquipo);
        } else {
            recordados.put(idEquipo, query);
        }
        model.addAttribute("hayFiltros", !query.isEmpty());

        List<TareaData> tareas = tareaService.allTareasEquipo(idEquipo, filtros.getCategoria(),
                        filtros.isDestacadas(), true).stream()
                .filter(filtros::deja)
                .collect(Collectors.toList());

        List<ColumnaEstado> columnas = new ArrayList<>();
        for (EstadoTareaEnum estado : EstadoTareaEnum.values()) {
            if (estado == EstadoTareaEnum.DESCARTADA && !filtros.isDescartadas()) {
                continue;
            }
            columnas.add(new ColumnaEstado(estado, tareas.stream()
                    .filter(t -> t.getEstado() == estado).collect(Collectors.toList()), LocaleContextHolder.getLocale()));
        }

        List<UsuarioData> miembros = miembrosOrdenados(idEquipo);

        model.addAttribute("columnas", columnas);
        model.addAttribute("estados", EstadoTareaEnum.values());
        // Límite de tareas en progreso: se compara con todas las del equipo, no solo las filtradas
        model.addAttribute("limiteEnProgreso", equipoService.recuperarEquipo(idEquipo).getLimiteEnProgreso());
        model.addAttribute("enProgresoEquipo", equipoService.tareasEnProgreso(idEquipo));
        model.addAttribute("numTareas", tareas.size());
        model.addAttribute("miembros", miembros);
        model.addAttribute("categorias", categoriaService.allCategoriasEquipo(idEquipo));
        model.addAttribute("categoriaSeleccionada", filtros.getCategoria());
        model.addAttribute("hitos", hitoService.hitosEquipo(idEquipo));
        model.addAttribute("hitoSeleccionado", filtros.getHito());
        // Si hay tareas del equipo borradas, se pueden recuperar con Deshacer o Ctrl+Z
        model.addAttribute("hayTareasBorradas", papeleraTareas.hayDeEquipo(idEquipo));
        return "estadosEquipo";
    }

    // Mueve una tarjeta de la vista de estados (arrastrándola, con el menú «Mover a…», con Subir y Bajar o
    // con Deshacer) y vuelve a la vista de estados con los mismos filtros. Sin ordenar, solo cambia el estado
    // (estado). Con ordenar=true, además la deja justo detrás de despuesDe (vacío: al principio de
    // la columna); sin estado, en la misma columna. Deja en el flash el estado y la tarea que tenía
    // delante, para Deshacer.
    @PostMapping("/equipos/{id}/tareas/{idTarea}/mover")
    public String moverTarea(@PathVariable("id") Long idEquipo, @PathVariable("idTarea") Long idTarea,
                             @RequestParam(required = false) EstadoTareaEnum estado,
                             @RequestParam(defaultValue = "false") boolean ordenar,
                             @RequestParam(required = false) Long despuesDe,
                             @ModelAttribute FiltrosEstados filtros, RedirectAttributes redirect) {
        UsuarioData usuario = comprobarMiembro(idEquipo, null);
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null || !idEquipo.equals(tarea.getEquipoId())) {
            throw new TareaNotFoundException();
        }
        EstadoTareaEnum destino = estado != null ? estado : tarea.getEstado();
        Long anterior = anteriorEnSuColumna(idEquipo, tarea);
        boolean cambiaEstado = destino != tarea.getEstado();
        boolean cambiaSitio = ordenar && (cambiaEstado || !Objects.equals(despuesDe, anterior));

        try {
            if (ordenar && cambiaSitio) {
                tareaService.mueveTarea(idTarea, destino, despuesDe, usuario.getId());
            } else if (cambiaEstado) {
                tareaService.cambiaEstadoTarea(idTarea, destino, usuario.getId());
            }
            if (cambiaEstado || cambiaSitio) {
                redirect.addFlashAttribute("mensaje", cambiaEstado
                        ? mensajes.texto("tablero.pasaA", tarea.getTitulo(),
                                mensajes.texto("enum.EstadoTareaEnum." + destino.name()))
                        : mensajes.texto("tablero.cambiaDeSitio", tarea.getTitulo()));
                redirect.addFlashAttribute("deshacerTareaId", idTarea);
                redirect.addFlashAttribute("deshacerEstado", tarea.getEstado());
                redirect.addFlashAttribute("deshacerDespuesDe", anterior);
            }
            if (cambiaEstado && destino == EstadoTareaEnum.IN_PROGRESS) {
                String aviso = equipoService.avisoLimiteEnProgreso(idEquipo, LocaleContextHolder.getLocale());
                if (aviso != null) {
                    redirect.addFlashAttribute("aviso", aviso);
                }
            }
        } catch (TareaServiceException e) {
            redirect.addFlashAttribute("error", mensajes.texto("tablero.error.mover", mensajes.error(e)));
        }
        return filtros.redirige(idEquipo, redirect);
    }

    // La tarea que va justo delante en su columna de la vista de estados (null si es la primera)
    private Long anteriorEnSuColumna(Long idEquipo, TareaData tarea) {
        Long anterior = null;
        for (TareaData t : tareaService.allTareasEquipo(idEquipo)) {
            if (t.getId().equals(tarea.getId())) {
                return anterior;
            }
            if (t.getEstado() == tarea.getEstado()) {
                anterior = t.getId();
            }
        }
        return anterior;
    }

    // Pestaña «Cronograma»: las tareas del equipo en una rejilla de semanas, desde el lunes de
    // la fecha «desde» (por defecto, de hace dos semanas). Con agrupar=responsable o agrupar=hito
    // se agrupan; una tarea compartida sale con cada responsable. Mismos filtros que la vista de estados.
    @GetMapping("/equipos/{id}/cronograma")
    public String cronogramaEquipo(@PathVariable("id") Long idEquipo,
                                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                                   @RequestParam(required = false) String agrupar,
                                   @ModelAttribute("filtros") FiltrosEstados filtros, Model model) {
        comprobarMiembro(idEquipo, model);

        List<TareaData> tareas = tareaService.allTareasEquipo(idEquipo, filtros.getCategoria(),
                        filtros.isDestacadas(), true).stream()
                .filter(filtros::deja)
                .collect(Collectors.toList());
        List<HitoData> hitos = hitoService.hitosEquipo(idEquipo);
        List<UsuarioData> miembros = miembrosOrdenados(idEquipo);

        Cronograma cronograma = new Cronograma(desde, LocalDate.now());
        List<TareaData> conFechas = new ArrayList<>();
        for (TareaData t : tareas) {
            if (t.getFechaInicio() == null && t.getFechaFin() == null) {
                cronograma.getSinFechas().add(t);
            } else {
                conFechas.add(t);
            }
        }
        // Por fecha de inicio (o de fin, si no tiene)
        conFechas.sort(Comparator.comparing((TareaData t) -> t.getFechaInicio() != null ? t.getFechaInicio() : t.getFechaFin())
                .thenComparing(t -> t.getFechaFin() != null ? t.getFechaFin() : t.getFechaInicio()));

        if ("responsable".equals(agrupar)) {
            for (UsuarioData m : miembros) {
                anadeGrupo(cronograma, m.getNombre() != null ? m.getNombre() : m.getEmail(),
                        conFechas.stream().filter(t -> t.getResponsableIds().contains(m.getId())));
            }
            anadeGrupo(cronograma, mensajes.texto("responsables.sinAsignar"), conFechas.stream().filter(TareaData::isSinAsignar));
        } else if ("hito".equals(agrupar)) {
            for (HitoData h : hitos) {
                anadeGrupo(cronograma, h.getNombre(), conFechas.stream().filter(t -> h.getId().equals(t.getHitoId())));
            }
            anadeGrupo(cronograma, mensajes.texto("cronograma.sinHito"), conFechas.stream().filter(t -> t.getHitoId() == null));
        } else {
            agrupar = null;
            anadeGrupo(cronograma, null, conFechas.stream());
        }
        hitos.forEach(cronograma::anadeHito);

        String base = "/equipos/" + idEquipo + "/cronograma";
        model.addAttribute("cronograma", cronograma);
        model.addAttribute("agrupar", agrupar);
        model.addAttribute("urlAnterior", urlCronograma(base, cronograma.getAnterior(), agrupar, filtros));
        model.addAttribute("urlSiguiente", urlCronograma(base, cronograma.getSiguiente(), agrupar, filtros));
        model.addAttribute("urlHoy", urlCronograma(base, null, agrupar, filtros));
        model.addAttribute("numTareas", tareas.size());
        model.addAttribute("miembros", miembros);
        model.addAttribute("categorias", categoriaService.allCategoriasEquipo(idEquipo));
        model.addAttribute("categoriaSeleccionada", filtros.getCategoria());
        model.addAttribute("hitos", hitos);
        model.addAttribute("hitoSeleccionado", filtros.getHito());
        return "cronogramaEquipo";
    }

    private static void anadeGrupo(Cronograma cronograma, String nombre, java.util.stream.Stream<TareaData> tareas) {
        Cronograma.GrupoCronograma grupo = new Cronograma.GrupoCronograma(nombre);
        tareas.map(cronograma::fila).forEach(grupo.getFilas()::add);
        // Sin agrupar sale aunque esté vacío, para ver la rejilla; los grupos vacíos no
        if (nombre == null || !grupo.getFilas().isEmpty()) {
            cronograma.getGrupos().add(grupo);
        }
    }

    // URL del cronograma con otra fecha de inicio (null: la de por defecto) y los mismos filtros
    private static String urlCronograma(String base, LocalDate desde, String agrupar, FiltrosEstados filtros) {
        UriComponentsBuilder url = UriComponentsBuilder.fromPath(base);
        if (desde != null) url.queryParam("desde", desde);
        if (agrupar != null) url.queryParam("agrupar", agrupar);
        if (filtros.getResponsable() != null) url.queryParam("responsable", filtros.getResponsable());
        if (filtros.getCategoria() != null) url.queryParam("categoria", filtros.getCategoria());
        if (filtros.getHito() != null) url.queryParam("hito", filtros.getHito());
        if (filtros.isDestacadas()) url.queryParam("destacadas", true);
        if (filtros.isVencidas()) url.queryParam("vencidas", true);
        if (filtros.isDescartadas()) url.queryParam("descartadas", true);
        return url.build().encode().toUriString();
    }

    private List<UsuarioData> miembrosOrdenados(Long idEquipo) {
        List<UsuarioData> miembros = equipoService.usuariosEquipo(idEquipo);
        miembros.sort(Comparator.comparing((UsuarioData m) -> m.getNombre() != null ? m.getNombre() : m.getEmail(),
                String.CASE_INSENSITIVE_ORDER));
        return miembros;
    }
}
