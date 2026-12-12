package madstodolist.service;

import madstodolist.model.EstadoTareaEnum;
import madstodolist.model.PrioridadTareaEnum;
import madstodolist.model.RecurrenciaTareaEnum;
import madstodolist.model.Tarea;
import madstodolist.model.Hito;
import madstodolist.repository.HitoRepository;
import madstodolist.repository.TareaRepository;
import madstodolist.model.Usuario;
import madstodolist.repository.UsuarioRepository;
import madstodolist.dto.EstadisticasEquipo;
import madstodolist.dto.EstadisticasMiembro;
import madstodolist.dto.Antiguedad;
import madstodolist.dto.CargaPrioridad;
import madstodolist.dto.CategoriaPendientes;
import madstodolist.dto.EstadisticasTareas;
import madstodolist.dto.Evolucion;
import madstodolist.dto.GraficasTareas;
import madstodolist.dto.Vencimientos;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.modelmapper.ModelMapper;
import madstodolist.model.Equipo;
import madstodolist.repository.EquipoRepository;
import madstodolist.model.Categoria;
import madstodolist.repository.CategoriaRepository;

import java.text.Normalizer;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Comparator;
import java.util.Set;
import java.util.HashSet;
import java.util.Collection;
import java.util.Locale;

import java.util.stream.Collectors;

import static madstodolist.service.ExcepcionConCodigo.args;


@Service
public class TareaService {

    Logger logger = LoggerFactory.getLogger(TareaService.class);

    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private HitoRepository hitoRepository;
    @Autowired
    private TareaRepository tareaRepository;
    @Autowired
    private ModelMapper modelMapper;
    @Autowired
    private EquipoRepository equipoRepository;
    @Autowired
    private CategoriaRepository categoriaRepository;
    @Autowired
    private Clock reloj;

    @Transactional
    public TareaData nuevaTareaUsuario(Long idUsuario, String tituloTarea) {
        logger.debug("Añadiendo tarea " + tituloTarea + " al usuario " + idUsuario);
        Usuario usuario = usuarioRepository.findById(idUsuario).orElse(null);
        if (usuario == null) {
            throw new TareaServiceException("tarea.error.usuarioNoExisteAlCrear", args(idUsuario, tituloTarea));
        }
        Tarea tarea = new Tarea(usuario, tituloTarea);
        tarea.setCreadaPor(usuario);
        tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }

    // Crea una tarea asociada a un equipo, sin saber quién la crea. El responsable es opcional:
    // si es null, la tarea queda sin asignar.
    @Transactional
    public TareaData nuevaTareaEquipo(Long idEquipo, Long idResponsable, String tituloTarea) {
        return nuevaTareaEquipo(idEquipo, idResponsable, tituloTarea, null);
    }

    // Como la anterior, y además guarda quién la crea (idCreador, opcional), que puede
    // no ser su responsable
    @Transactional
    public TareaData nuevaTareaEquipo(Long idEquipo, Long idResponsable, String tituloTarea, Long idCreador) {
        return nuevaTareaEquipo(idEquipo, idResponsable == null ? Set.of() : Set.of(idResponsable),
                tituloTarea, idCreador);
    }

    // Crea una tarea de equipo con varios responsables (vacío: sin asignar), todos miembros del
    // equipo, y guarda quién la crea (idCreador, opcional)
    @Transactional
    public TareaData nuevaTareaEquipo(Long idEquipo, Collection<Long> idsResponsables, String tituloTarea,
                                      Long idCreador) {
        logger.debug("Añadiendo tarea " + tituloTarea + " al equipo " + idEquipo);
        if (tituloTarea == null || tituloTarea.trim().isEmpty()) {
            throw new TareaServiceException("tarea.error.tituloVacio", args());
        }
        Equipo equipo = equipoRepository.findById(idEquipo).orElse(null);
        if (equipo == null) {
            throw new TareaServiceException("tarea.error.equipoNoExisteAlCrear", args(idEquipo, tituloTarea));
        }
        Tarea tarea = new Tarea(equipo, tituloTarea.trim());
        tarea.getResponsables().addAll(miembros(equipo, idsResponsables));
        // Al final del tablero
        tarea.setPosicion(tareaRepository.findByEquipoIdOrderByIdAsc(idEquipo).stream()
                .map(Tarea::getPosicion).filter(Objects::nonNull).max(Integer::compare).orElse(0) + 1);
        if (idCreador != null) {
            usuarioRepository.findById(idCreador).ifPresent(tarea::setCreadaPor);
        }
        // En un equipo conectado a GitHub, la tarea nueva tiene que crear su issue
        if (equipo.getGithubRepo() != null) {
            tarea.setGithubPendiente(true);
            tarea.setGithubPendienteUsuario(tarea.getCreadaPor());
        }
        tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }

    // Los usuarios de esos ids (los null se ignoran), comprobando que son miembros del equipo
    private Set<Usuario> miembros(Equipo equipo, Collection<Long> idsUsuarios) {
        Set<Usuario> usuarios = new HashSet<>();
        if (idsUsuarios == null) {
            return usuarios;
        }
        for (Long idUsuario : idsUsuarios) {
            if (idUsuario == null) {
                continue;
            }
            Usuario usuario = usuarioRepository.findById(idUsuario).orElse(null);
            if (usuario == null) {
                throw new TareaServiceException("equipo.error.usuarioNoExiste", args(idUsuario));
            }
            if (!equipo.getUsuarios().contains(usuario)) {
                throw new TareaServiceException("equipo.error.noPertenece", args(idUsuario, equipo.getId()));
            }
            usuarios.add(usuario);
        }
        return usuarios;
    }

    // La tarea de equipo con ese id (si no existe o no es de un equipo, lanza la excepción)
    private Tarea tareaDeEquipo(Long idTarea) {
        Tarea tarea = tareaRepository.findById(idTarea).orElse(null);
        if (tarea == null) {
            throw new TareaServiceException("tarea.error.noExiste", args(idTarea));
        }
        if (tarea.getEquipo() == null) {
            throw new TareaServiceException("tarea.error.sinEquipo", args(idTarea));
        }
        return tarea;
    }

    // Orden de las tareas de un equipo: por posición (las que no tienen, al final) y por id
    private static final Comparator<Tarea> ORDEN_EQUIPO = Comparator
            .comparing(Tarea::getPosicion, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(Tarea::getId);

    // Lo que hace soltar una tarjeta en el tablero: la pone en el estado de la columna, justo
    // detrás de idAnterior (que tiene que ser de esa columna), o al principio de la columna si
    // idAnterior es null. Renumera las posiciones del equipo; solo se guardan las que cambian.
    @Transactional
    public TareaData mueveTarea(Long idTarea, EstadoTareaEnum estado, Long idAnterior) {
        return mueveTarea(idTarea, estado, idAnterior, null);
    }

    // Como la anterior, sabiendo quién mueve la tarjeta (idUsuario, opcional). Si así se completa
    // una tarea recurrente, crea la siguiente repetición (al final del tablero), como cambiaEstadoTarea.
    @Transactional
    public TareaData mueveTarea(Long idTarea, EstadoTareaEnum estado, Long idAnterior, Long idUsuario) {
        Tarea tarea = tareaDeEquipo(idTarea);
        Tarea anterior = null;
        if (idAnterior != null) {
            anterior = tareaRepository.findById(idAnterior).orElse(null);
            if (anterior == null || anterior.equals(tarea) || !tarea.getEquipo().equals(anterior.getEquipo())
                    || anterior.getEstado() != estado) {
                throw new TareaServiceException("tarea.error.noEstaEnColumna", args(idAnterior));
            }
        }
        List<Tarea> tareas = tareaRepository.findByEquipoIdOrderByIdAsc(tarea.getEquipo().getId()).stream()
                .sorted(ORDEN_EQUIPO).collect(Collectors.toList());
        tareas.remove(tarea);
        int sitio;
        if (anterior != null) {
            sitio = tareas.indexOf(anterior) + 1;
        } else {
            sitio = tareas.size();
            for (int i = 0; i < tareas.size(); i++) {
                if (tareas.get(i).getEstado() == estado) {
                    sitio = i;
                    break;
                }
            }
        }
        tareas.add(sitio, tarea);
        EstadoTareaEnum anteriorEstado = tarea.getEstado();
        tarea.setEstado(estado);
        for (int i = 0; i < tareas.size(); i++) {
            if (!Integer.valueOf(i + 1).equals(tareas.get(i).getPosicion())) {
                tareas.get(i).setPosicion(i + 1);
            }
        }
        creaSiguienteRepeticion(tarea, anteriorEstado, idUsuario);
        return modelMapper.map(tareaRepository.save(tarea), TareaData.class);
    }

    // Pone la tarea de equipo en un hito de su equipo (null: sin hito)
    @Transactional
    public TareaData asignaHito(Long idTarea, Long idHito) {
        Tarea tarea = tareaDeEquipo(idTarea);
        Hito hito = null;
        if (idHito != null) {
            hito = hitoRepository.findById(idHito).orElse(null);
            if (hito == null) {
                throw new TareaServiceException("hito.error.noExiste", args(idHito));
            }
            if (!hito.getEquipo().equals(tarea.getEquipo())) {
                throw new TareaServiceException("hito.error.deOtroEquipo", args());
            }
        }
        tarea.setHito(hito);
        return modelMapper.map(tareaRepository.save(tarea), TareaData.class);
    }

    // Pone a la tarea de equipo exactamente estos responsables (vacío o null: sin asignar)
    @Transactional
    public TareaData asignaResponsables(Long idTarea, Collection<Long> idsResponsables) {
        Tarea tarea = tareaDeEquipo(idTarea);
        Set<Usuario> responsables = miembros(tarea.getEquipo(), idsResponsables);
        tarea.getResponsables().clear();
        tarea.getResponsables().addAll(responsables);
        return modelMapper.map(tareaRepository.save(tarea), TareaData.class);
    }

    // Añade un responsable a la tarea de equipo, sin quitar a los que ya tenía
    @Transactional
    public TareaData anadeResponsable(Long idTarea, Long idUsuario) {
        Tarea tarea = tareaDeEquipo(idTarea);
        tarea.getResponsables().addAll(miembros(tarea.getEquipo(), Set.of(idUsuario)));
        return modelMapper.map(tareaRepository.save(tarea), TareaData.class);
    }

    // Quita un responsable de la tarea de equipo. Sin ninguno, queda sin asignar.
    @Transactional
    public TareaData quitaResponsable(Long idTarea, Long idUsuario) {
        Tarea tarea = tareaDeEquipo(idTarea);
        tarea.getResponsables().removeIf(u -> u.getId().equals(idUsuario));
        return modelMapper.map(tareaRepository.save(tarea), TareaData.class);
    }

    // Quita a un assignee de GitHub que no es del equipo (por su usuario de GitHub)
    @Transactional
    public TareaData quitaResponsableGitHub(Long idTarea, String login) {
        Tarea tarea = tareaDeEquipo(idTarea);
        List<String> ajenos = tarea.getGithubAjenos();
        ajenos.removeIf(l -> l.equalsIgnoreCase(login));
        tarea.setGithubAjenos(ajenos);
        return modelMapper.map(tareaRepository.save(tarea), TareaData.class);
    }

    // Pone exactamente estos assignees de GitHub que no son del equipo (lo usa Deshacer)
    @Transactional
    public TareaData ponResponsablesGitHub(Long idTarea, Collection<String> logins) {
        Tarea tarea = tareaDeEquipo(idTarea);
        tarea.setGithubAjenos(logins);
        return modelMapper.map(tareaRepository.save(tarea), TareaData.class);
    }

    // Lo que hace arrastrar la tarjeta de una columna del reparto a otra: quita al responsable
    // de la columna de origen (desde; null si es «Sin asignar») y pone al de la de destino
    // (hacia; null si es «Sin asignar»). Los demás responsables se quedan.
    @Transactional
    public TareaData cambiaResponsable(Long idTarea, Long desde, Long hacia) {
        Tarea tarea = tareaDeEquipo(idTarea);
        if (hacia != null && !hacia.equals(desde)
                && tarea.getResponsables().stream().anyMatch(u -> u.getId().equals(hacia))) {
            throw new TareaServiceException("tarea.error.yaResponsable", args());
        }
        Set<Usuario> nuevos = miembros(tarea.getEquipo(), hacia == null ? Set.of() : Set.of(hacia));
        if (desde != null) {
            tarea.getResponsables().removeIf(u -> u.getId().equals(desde));
        }
        tarea.getResponsables().addAll(nuevos);
        return modelMapper.map(tareaRepository.save(tarea), TareaData.class);
    }

    @Transactional(readOnly = true)
    public List<TareaData> allTareasEquipo(Long idEquipo) {

        //logger.debug("Devolviendo todas las tareas del equipo " + idEquipo);

        if(!equipoRepository.findById(idEquipo).isPresent()) {

            throw new TareaServiceException("tarea.error.equipoNoExisteAlListar", args(idEquipo));
        }

        return tareaRepository.findByEquipoIdOrderByIdAsc(idEquipo).stream()
                .sorted(ORDEN_EQUIPO)
                .map(tarea -> modelMapper.map(tarea, TareaData.class))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<TareaData> allTareasUsuario(Long idUsuario) {
        //logger.debug("Devolviendo las tareas personales del usuario " + idUsuario);

        if(!usuarioRepository.findById(idUsuario).isPresent()) {

            throw new TareaServiceException("tarea.error.usuarioNoExisteAlListar", args(idUsuario));
        }

        return tareaRepository.findByUsuarioIdAndEquipoIsNullOrderByIdAsc(idUsuario).stream()
                .map(tarea -> modelMapper.map(tarea, TareaData.class))
                .collect(Collectors.toList());
    }

    // Estadísticas de las tareas personales del usuario (no las de sus equipos), en todos
    // los estados: pendientes, hechas y descartadas
    @Transactional(readOnly = true)
    public EstadisticasTareas estadisticasUsuario(Long idUsuario) {
        if (!usuarioRepository.existsById(idUsuario)) {
            throw new TareaServiceException("tarea.error.usuarioNoExisteEstadisticas", args(idUsuario));
        }
        return EstadisticasTareas.de(allTareasUsuario(idUsuario));
    }

    // Estadísticas de las tareas del equipo, con los miembros por nombre
    @Transactional(readOnly = true)
    public EstadisticasEquipo estadisticasEquipo(Long idEquipo) {
        return estadisticasEquipo(idEquipo, null);
    }

    // Estadísticas de las tareas del equipo: el total, una fila por miembro (primero el usuario
    // logeado, si se indica, y después por nombre) y las sin asignar. Como en el reparto, una tarea
    // compartida cuenta en cada responsable y es «sin asignar» la que no tiene responsables ni en el
    // equipo ni en GitHub (TareaData.isSinAsignar); la que solo tiene assignees de GitHub que no son
    // del equipo cuenta en el total, pero no tiene fila.
    @Transactional(readOnly = true)
    public EstadisticasEquipo estadisticasEquipo(Long idEquipo, Long idUsuarioLogeado) {
        Equipo equipo = equipoRepository.findById(idEquipo).orElse(null);
        if (equipo == null) {
            throw new TareaServiceException("tarea.error.equipoNoExisteEstadisticas", args(idEquipo));
        }
        List<TareaData> tareas = allTareasEquipo(idEquipo);

        List<EstadisticasMiembro> miembros = miembrosOrdenados(equipo, idUsuarioLogeado).stream()
                .map(m -> new EstadisticasMiembro(m, m.getId().equals(idUsuarioLogeado),
                        EstadisticasTareas.de(tareas.stream()
                                .filter(t -> t.getResponsableIds().contains(m.getId()))
                                .collect(Collectors.toList()))))
                .collect(Collectors.toList());

        return new EstadisticasEquipo(EstadisticasTareas.de(tareas), miembros,
                EstadisticasTareas.de(tareas.stream().filter(TareaData::isSinAsignar).collect(Collectors.toList())));
    }

    // Los miembros del equipo: primero el usuario logeado (si se indica) y después por nombre
    // (o email si no tienen), como en la ficha del equipo
    private List<UsuarioData> miembrosOrdenados(Equipo equipo, Long idUsuarioLogeado) {
        return equipo.getUsuarios().stream()
                .map(usuario -> modelMapper.map(usuario, UsuarioData.class))
                .sorted(Comparator.comparing((UsuarioData m) -> !m.getId().equals(idUsuarioLogeado))
                        .thenComparing(m -> m.getNombre() != null ? m.getNombre() : m.getEmail(),
                                String.CASE_INSENSITIVE_ORDER))
                .collect(Collectors.toList());
    }

    // Gráficas de las tareas personales del usuario (sin carga por miembro), con hoy según el reloj
    @Transactional(readOnly = true)
    public GraficasTareas graficasUsuario(Long idUsuario) {
        if (!usuarioRepository.existsById(idUsuario)) {
            throw new TareaServiceException("tarea.error.usuarioNoExisteEstadisticas", args(idUsuario));
        }
        return graficas(allTareasUsuario(idUsuario), null);
    }

    // Gráficas de las tareas del equipo, con la carga de cada miembro (en el orden de
    // estadisticasEquipo) y de «Sin asignar», con el mismo criterio que la barra por miembro
    @Transactional(readOnly = true)
    public GraficasTareas graficasEquipo(Long idEquipo, Long idUsuarioLogeado) {
        Equipo equipo = equipoRepository.findById(idEquipo).orElse(null);
        if (equipo == null) {
            throw new TareaServiceException("tarea.error.equipoNoExisteEstadisticas", args(idEquipo));
        }
        List<TareaData> tareas = allTareasEquipo(idEquipo);
        List<CargaPrioridad> carga = miembrosOrdenados(equipo, idUsuarioLogeado).stream()
                .map(m -> CargaPrioridad.de(m, m.getId().equals(idUsuarioLogeado), tareas.stream()
                        .filter(t -> t.getResponsableIds().contains(m.getId()))
                        .collect(Collectors.toList())))
                .collect(Collectors.toList());
        carga.add(CargaPrioridad.de(null, false,
                tareas.stream().filter(TareaData::isSinAsignar).collect(Collectors.toList())));
        int maximo = carga.stream().mapToInt(CargaPrioridad::getTotal).max().orElse(0);
        carga.forEach(c -> c.conMaximo(maximo));
        return graficas(tareas, carga);
    }

    private GraficasTareas graficas(List<TareaData> tareas, List<CargaPrioridad> carga) {
        LocalDate hoy = LocalDate.now(reloj);
        return new GraficasTareas(carga, Vencimientos.de(tareas, hoy), CategoriaPendientes.de(tareas),
                Antiguedad.de(tareas, hoy), Evolucion.de(tareas, hoy));
    }

    @Transactional(readOnly = true)
    public TareaData findById(Long tareaId) {
        logger.debug("Buscando tarea " + tareaId);
        Tarea tarea = tareaRepository.findById(tareaId).orElse(null);
        if (tarea == null) return null;
        else return modelMapper.map(tarea, TareaData.class);
    }

    @Transactional
    public TareaData modificaTarea(Long idTarea, String nuevoTitulo) {
        logger.debug("Modificando tarea " + idTarea + " - " + nuevoTitulo);
        Tarea tarea = tareaRepository.findById(idTarea).orElse(null);
        if (tarea == null) {
            throw new TareaServiceException("tarea.error.noExiste", args(idTarea));
        }
        tarea.setTitulo(nuevoTitulo);
        tarea = tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }

    // Cada tarea tiene como máximo una descripción: si ya tenía una, se sustituye
    @Transactional
    public TareaData guardaDescripcion(Long idTarea, String descripcion) {
        logger.debug("Guardando la descripción de la tarea " + idTarea);
        if (descripcion == null || descripcion.trim().isEmpty()) {
            throw new TareaServiceException("tarea.error.descripcionVacia", args());
        }
        Tarea tarea = tareaRepository.findById(idTarea).orElse(null);
        if (tarea == null) {
            throw new TareaServiceException("tarea.error.noExiste", args(idTarea));
        }
        tarea.setDescripcion(descripcion.trim());
        tarea = tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }

    @Transactional
    public TareaData borraDescripcion(Long idTarea) {
        logger.debug("Borrando la descripción de la tarea " + idTarea);
        Tarea tarea = tareaRepository.findById(idTarea).orElse(null);
        if (tarea == null) {
            throw new TareaServiceException("tarea.error.noExiste", args(idTarea));
        }
        tarea.setDescripcion(null);
        tarea = tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }

    // Pone la descripción que llega de los formularios de crear y editar la tarea, donde
    // es opcional: si viene vacía o solo con espacios, la tarea se queda sin descripción
    @Transactional
    public TareaData asignaDescripcion(Long idTarea, String descripcion) {
        if (descripcion == null || descripcion.trim().isEmpty()) {
            return borraDescripcion(idTarea);
        }
        return guardaDescripcion(idTarea, descripcion);
    }

    // Borra la tarea y devuelve una copia de cómo estaba, para poder deshacer el borrado con restauraTarea
    @Transactional
    public TareaData borraTarea(Long idTarea) {
        logger.debug("Borrando tarea " + idTarea);
        Tarea tarea = tareaRepository.findById(idTarea).orElse(null);
        if (tarea == null) {
            throw new TareaServiceException("tarea.error.noExiste", args(idTarea));
        }
        TareaData copia = modelMapper.map(tarea, TareaData.class);
        tareaRepository.delete(tarea);
        return copia;
    }

    // Vuelve a crear una tarea borrada a partir de la copia que devolvió borraTarea.
    // La tarea recuperada tiene un id nuevo, y conserva título, descripción, estado, destacada, prioridad, fechas, recurrencia, creador y fecha de creación.
    // Si alguna de sus categorías ya no existe, vuelve sin ella; si era de un equipo, vuelve con los responsables
    // que siguen siendo miembros. Si su usuario o su equipo ya no existen, no se puede recuperar.
    @Transactional
    public TareaData restauraTarea(TareaData copia) {
        logger.debug("Recuperando la tarea borrada " + copia.getTitulo());
        Tarea tarea;
        if (copia.getEquipoId() == null) {
            Usuario usuario = copia.getUsuarioId() == null ? null
                    : usuarioRepository.findById(copia.getUsuarioId()).orElse(null);
            if (usuario == null) {
                throw new TareaServiceException("tarea.error.usuarioNoExiste", args(copia.getTitulo()));
            }
            tarea = new Tarea(usuario, copia.getTitulo());
        } else {
            Equipo equipo = equipoRepository.findById(copia.getEquipoId()).orElse(null);
            if (equipo == null) {
                throw new TareaServiceException("tarea.error.equipoNoExiste", args(copia.getTitulo()));
            }
            tarea = new Tarea(equipo, copia.getTitulo());
            // Vuelve a su sitio del tablero
            tarea.setPosicion(copia.getPosicion());
            // Y a su issue de GitHub, si el equipo sigue conectado (al enviarla se reabre)
            if (equipo.getGithubRepo() != null) {
                tarea.setGithubIssue(copia.getGithubIssue());
                tarea.setGithubAjenos(copia.getGithubAjenos());
            }
            // Vuelve a su hito, si sigue existiendo
            if (copia.getHitoId() != null) {
                hitoRepository.findById(copia.getHitoId())
                        .filter(h -> h.getEquipo().equals(equipo))
                        .ifPresent(tarea::setHito);
            }
            // Vuelven los responsables que siguen en el equipo
            equipo.getUsuarios().stream()
                    .filter(u -> copia.getResponsableIds().contains(u.getId()))
                    .forEach(tarea.getResponsables()::add);
        }
        tarea.setDescripcion(copia.getDescripcion());
        if (copia.getEstado() != null) {
            tarea.setEstado(copia.getEstado());
        }
        tarea.setDestacada(copia.isDestacada());
        tarea.setPrioridad(copia.getPrioridad());
        tarea.setFechaInicio(copia.getFechaInicio());
        tarea.setFechaFin(copia.getFechaFin());
        tarea.setRecurrencia(copia.getRecurrencia());
        tarea.setCreadaEn(copia.getCreadaEn());
        tarea.setCompletadaEn(copia.getCompletadaEn());
        tarea.setGithubAutor(copia.getGithubAutor());
        if (copia.getCreadaPorId() != null) {
            usuarioRepository.findById(copia.getCreadaPorId()).ifPresent(tarea::setCreadaPor);
        }
        // Las categorías que ya no existan se pierden
        for (Long idCategoria : copia.getCategoriaIds()) {
            categoriaRepository.findById(idCategoria).ifPresent(tarea.getCategorias()::add);
        }
        tarea = tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }

    @Transactional
    public boolean usuarioContieneTarea(Long usuarioId, Long tareaId) {
        Tarea tarea = tareaRepository.findById(tareaId).orElse(null);
        Usuario usuario = usuarioRepository.findById(usuarioId).orElse(null);
        if (tarea == null || usuario == null) {
            throw new TareaServiceException("tarea.error.noExisteTareaOUsuario", args());
        }
        return usuario.getTareas().contains(tarea);
    }

    // Modifica el título de una tarea de equipo y deja como único responsable a idResponsable
    // (null: sin asignar). El responsable debe pertenecer al equipo de la tarea.
    @Transactional
    public TareaData modificaTareaEquipo(Long idTarea, String nuevoTitulo, Long idResponsable) {
        return modificaTareaEquipo(idTarea, nuevoTitulo, idResponsable == null ? Set.of() : Set.of(idResponsable));
    }

    // Modifica el título y los responsables de una tarea de equipo (vacío: sin asignar).
    // Todos deben pertenecer al equipo de la tarea; si alguno no, no se cambia nada.
    @Transactional
    public TareaData modificaTareaEquipo(Long idTarea, String nuevoTitulo, Collection<Long> idsResponsables) {
        if (nuevoTitulo == null || nuevoTitulo.trim().isEmpty()) {
            throw new TareaServiceException("tarea.error.tituloVacio", args());
        }
        Tarea tarea = tareaDeEquipo(idTarea);
        Set<Usuario> responsables = miembros(tarea.getEquipo(), idsResponsables);
        tarea.setTitulo(nuevoTitulo.trim());
        tarea.getResponsables().clear();
        tarea.getResponsables().addAll(responsables);
        tarea = tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }

    @Transactional
    public TareaData cambiaEstadoTarea(Long idTarea, EstadoTareaEnum nuevoEstado) {
        return cambiaEstadoTarea(idTarea, nuevoEstado, null);
    }

    // Como la anterior, sabiendo quién hace el cambio (idUsuario, opcional). Si así se completa
    // una tarea recurrente, crea la siguiente repetición, y quien la completa es quien la crea.
    @Transactional
    public TareaData cambiaEstadoTarea(Long idTarea, EstadoTareaEnum nuevoEstado, Long idUsuario) {
        logger.debug("Cambiando el estado de la tarea " + idTarea + " a " + nuevoEstado);

        if (nuevoEstado == null) {
            throw new TareaServiceException("tarea.error.estadoNulo", args());
        }

        Tarea tarea = tareaRepository.findById(idTarea).orElse(null);
        if (tarea == null) {
            throw new TareaServiceException("tarea.error.noExiste", args(idTarea));
        }
        EstadoTareaEnum anterior = tarea.getEstado();
        tarea.setEstado(nuevoEstado);
        creaSiguienteRepeticion(tarea, anterior, idUsuario);
        tarea = tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }

    // Si la tarea es recurrente y acaba de pasar a Hecha desde un estado abierto, crea su siguiente
    // repetición y la tarea deja de ser recurrente (así, completarla otra vez no crea otra).
    // La nueva se crea como cualquier tarea nueva (posición en el tablero, creadaPor y, en un equipo
    // conectado a GitHub, githubPendiente para que cree su issue), por hacer, con sus fechas un periodo
    // después y copiando título, descripción, prioridad, destacada, categorías y los responsables que
    // siguen en el equipo. No copia el hito, el estado ni nada de GitHub. La crea idUsuario (quien la
    // completa) o, si no se sabe, quien creó la original.
    private void creaSiguienteRepeticion(Tarea tarea, EstadoTareaEnum anterior, Long idUsuario) {
        RecurrenciaTareaEnum recurrencia = tarea.getRecurrencia();
        if (recurrencia == null || tarea.getEstado() != EstadoTareaEnum.DONE
                || (anterior != null && anterior.isCerrada())) {
            return;
        }
        TareaData creada;
        if (tarea.getEquipo() == null) {
            creada = nuevaTareaUsuario(tarea.getUsuario().getId(), tarea.getTitulo());
        } else {
            Equipo equipo = tarea.getEquipo();
            Long idCreador = idUsuario != null ? idUsuario
                    : tarea.getCreadaPor() == null ? null : tarea.getCreadaPor().getId();
            List<Long> responsables = tarea.getResponsables().stream()
                    .filter(equipo.getUsuarios()::contains)
                    .map(Usuario::getId)
                    .collect(Collectors.toList());
            creada = nuevaTareaEquipo(equipo.getId(), responsables, tarea.getTitulo(), idCreador);
        }
        Tarea nueva = tareaRepository.findById(creada.getId()).orElseThrow();
        nueva.setDescripcion(tarea.getDescripcion());
        nueva.setPrioridad(tarea.getPrioridad());
        nueva.setDestacada(tarea.isDestacada());
        nueva.getCategorias().addAll(tarea.getCategorias());
        if (tarea.getFechaInicio() != null) {
            nueva.setFechaInicio(recurrencia.siguiente(tarea.getFechaInicio()));
        }
        if (tarea.getFechaFin() != null) {
            nueva.setFechaFin(recurrencia.siguiente(tarea.getFechaFin()));
        }
        nueva.setRecurrencia(recurrencia);
        tareaRepository.save(nueva);
        tarea.setRecurrencia(null);
    }

    // Tareas del equipo de una categoría. Si idCategoria es null, todas.
    @Transactional(readOnly = true)
    public List<TareaData> allTareasEquipo(Long idEquipo, Long idCategoria) {
        if (idCategoria == null) {
            return allTareasEquipo(idEquipo);
        }
        if (!equipoRepository.findById(idEquipo).isPresent()) {
            throw new TareaServiceException("tarea.error.equipoNoExisteAlListar", args(idEquipo));
        }
        return tareaRepository.findByEquipoIdAndCategoriasIdOrderByIdAsc(idEquipo, idCategoria).stream()
                .sorted(ORDEN_EQUIPO)
                .map(tarea -> modelMapper.map(tarea, TareaData.class))
                .collect(Collectors.toList());
    }

    // Tareas personales del usuario de una categoría. Si idCategoria es null, todas.
    @Transactional(readOnly = true)
    public List<TareaData> allTareasUsuario(Long idUsuario, Long idCategoria) {
        if (idCategoria == null) {
            return allTareasUsuario(idUsuario);
        }
        if (!usuarioRepository.findById(idUsuario).isPresent()) {
            throw new TareaServiceException("tarea.error.usuarioNoExisteAlListar", args(idUsuario));
        }
        return tareaRepository.findByUsuarioIdAndEquipoIsNullAndCategoriasIdOrderByIdAsc(idUsuario, idCategoria).stream()
                .map(tarea -> modelMapper.map(tarea, TareaData.class))
                .collect(Collectors.toList());
    }

    // Tareas del equipo de una categoría (todas si idCategoria es null),
    // y solo las destacadas si soloDestacadas es true.
    @Transactional(readOnly = true)
    public List<TareaData> allTareasEquipo(Long idEquipo, Long idCategoria, boolean soloDestacadas) {
        return filtraDestacadas(allTareasEquipo(idEquipo, idCategoria), soloDestacadas);
    }

    // Tareas personales del usuario de una categoría (todas si idCategoria es null),
    // y solo las destacadas si soloDestacadas es true.
    @Transactional(readOnly = true)
    public List<TareaData> allTareasUsuario(Long idUsuario, Long idCategoria, boolean soloDestacadas) {
        return filtraDestacadas(allTareasUsuario(idUsuario, idCategoria), soloDestacadas);
    }

    // Como la anterior, y además sin las tareas completadas ni las descartadas
    // salvo que verCompletadas sea true.
    @Transactional(readOnly = true)
    public List<TareaData> allTareasEquipo(Long idEquipo, Long idCategoria, boolean soloDestacadas,
                                           boolean verCompletadas) {
        return filtraCompletadas(allTareasEquipo(idEquipo, idCategoria, soloDestacadas), verCompletadas);
    }

    // Como la anterior, y además sin las tareas completadas ni las descartadas
    // salvo que verCompletadas sea true.
    @Transactional(readOnly = true)
    public List<TareaData> allTareasUsuario(Long idUsuario, Long idCategoria, boolean soloDestacadas,
                                            boolean verCompletadas) {
        return filtraCompletadas(allTareasUsuario(idUsuario, idCategoria, soloDestacadas), verCompletadas);
    }

    // Como la anterior, y además solo las tareas del estado indicado.
    // Si estado es null no se filtra por estado. Si se pide un estado, se muestran
    // sus tareas aunque estén hechas o descartadas y no se haya pedido verlas.
    @Transactional(readOnly = true)
    public List<TareaData> allTareasEquipo(Long idEquipo, Long idCategoria, boolean soloDestacadas,
                                           boolean verCompletadas, EstadoTareaEnum estado) {
        return filtraEstado(allTareasEquipo(idEquipo, idCategoria, soloDestacadas, verCompletadas || estado != null),
                estado);
    }

    // Como la anterior, y además solo las tareas con el texto buscado en el título o en
    // la descripción, sin distinguir mayúsculas ni tildes. Si buscar es null o se queda
    // vacío al quitarle los espacios de los extremos, no se filtra por texto.
    @Transactional(readOnly = true)
    public List<TareaData> allTareasEquipo(Long idEquipo, Long idCategoria, boolean soloDestacadas,
                                           boolean verCompletadas, EstadoTareaEnum estado, String buscar) {
        return filtraTexto(allTareasEquipo(idEquipo, idCategoria, soloDestacadas, verCompletadas, estado), buscar);
    }

    // Como la anterior, y además solo las tareas del estado indicado.
    // Si estado es null no se filtra por estado. Si se pide un estado, se muestran
    // sus tareas aunque estén hechas o descartadas y no se haya pedido verlas.
    @Transactional(readOnly = true)
    public List<TareaData> allTareasUsuario(Long idUsuario, Long idCategoria, boolean soloDestacadas,
                                            boolean verCompletadas, EstadoTareaEnum estado) {
        return filtraEstado(allTareasUsuario(idUsuario, idCategoria, soloDestacadas, verCompletadas || estado != null),
                estado);
    }

    // Como la anterior, y además solo las tareas con el texto buscado en el título o en
    // la descripción, sin distinguir mayúsculas ni tildes. Si buscar es null o se queda
    // vacío al quitarle los espacios de los extremos, no se filtra por texto.
    @Transactional(readOnly = true)
    public List<TareaData> allTareasUsuario(Long idUsuario, Long idCategoria, boolean soloDestacadas,
                                            boolean verCompletadas, EstadoTareaEnum estado, String buscar) {
        return filtraTexto(allTareasUsuario(idUsuario, idCategoria, soloDestacadas, verCompletadas, estado), buscar);
    }

    private List<TareaData> filtraCompletadas(List<TareaData> tareas, boolean verCompletadas) {
        if (verCompletadas) {
            return tareas;
        }
        return tareas.stream().filter(t -> t.getEstado() == null || !t.getEstado().isCerrada()).collect(Collectors.toList());
    }

    private List<TareaData> filtraDestacadas(List<TareaData> tareas, boolean soloDestacadas) {
        if (!soloDestacadas) {
            return tareas;
        }
        return tareas.stream().filter(TareaData::isDestacada).collect(Collectors.toList());
    }

    private List<TareaData> filtraEstado(List<TareaData> tareas, EstadoTareaEnum estado) {
        if (estado == null) {
            return tareas;
        }
        return tareas.stream().filter(t -> t.getEstado() == estado).collect(Collectors.toList());
    }

    private List<TareaData> filtraTexto(List<TareaData> tareas, String buscar) {
        if (buscar == null || buscar.trim().isEmpty()) {
            return tareas;
        }
        String texto = normaliza(buscar.trim());
        return tareas.stream()
                .filter(t -> normaliza(t.getTitulo()).contains(texto) || normaliza(t.getDescripcion()).contains(texto))
                .collect(Collectors.toList());
    }

    // Pasa el texto a minúsculas y le quita las tildes y demás marcas diacríticas
    // (NFD separa "ó" en "o" + tilde, y \p{M} quita la tilde), para comparar "Camión" con "camion".
    // Un texto null (una tarea sin descripción) se trata como vacío.
    private static String normaliza(String texto) {
        if (texto == null) {
            return "";
        }
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }

    // Marca la tarea como destacada o le quita la marca. Recibe el valor nuevo
    // (no lo alterna), así que repetir la petición no deshace el cambio.
    @Transactional
    public TareaData cambiaDestacada(Long idTarea, boolean destacada) {
        logger.debug("Cambiando destacada de la tarea " + idTarea + " a " + destacada);
        Tarea tarea = tareaRepository.findById(idTarea).orElse(null);
        if (tarea == null) {
            throw new TareaServiceException("tarea.error.noExiste", args(idTarea));
        }
        tarea.setDestacada(destacada);
        tarea = tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }

    // Cambia la prioridad de la tarea. Con null se queda sin prioridad (como una issue de GitHub sin ella).
    @Transactional
    public TareaData asignaPrioridad(Long idTarea, PrioridadTareaEnum prioridad) {
        logger.debug("Asignando la prioridad " + prioridad + " a la tarea " + idTarea);
        Tarea tarea = tareaRepository.findById(idTarea).orElse(null);
        if (tarea == null) {
            throw new TareaServiceException("tarea.error.noExiste", args(idTarea));
        }
        tarea.setPrioridad(prioridad);
        tarea = tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }

    // Comprueba que las fechas de una tarea son válidas: las dos son opcionales, pero
    // si están las dos, la de fin no puede ser anterior a la de inicio. Los controladores
    // la usan antes de crear o modificar una tarea, para no dejarla a medias.
    public void compruebaFechas(LocalDate fechaInicio, LocalDate fechaFin) {
        if (fechaInicio != null && fechaFin != null && fechaFin.isBefore(fechaInicio)) {
            throw new TareaServiceException("tarea.error.fechas", args());
        }
    }

    // Asigna a la tarea su fecha de inicio y su fecha de fin. Las dos son opcionales:
    // con null se quita esa fecha. Si están las dos, la de fin no puede ser anterior a la de inicio.
    @Transactional
    public TareaData asignaFechas(Long idTarea, LocalDate fechaInicio, LocalDate fechaFin) {
        logger.debug("Asignando las fechas " + fechaInicio + " - " + fechaFin + " a la tarea " + idTarea);
        compruebaFechas(fechaInicio, fechaFin);
        Tarea tarea = tareaRepository.findById(idTarea).orElse(null);
        if (tarea == null) {
            throw new TareaServiceException("tarea.error.noExiste", args(idTarea));
        }
        tarea.setFechaInicio(fechaInicio);
        tarea.setFechaFin(fechaFin);
        tarea = tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }

    // Tareas personales del usuario que se ven en el calendario entre desde y hasta
    @Transactional(readOnly = true)
    public List<TareaData> tareasUsuarioEnPeriodo(Long idUsuario, LocalDate desde, LocalDate hasta) {
        return enCalendario(allTareasUsuario(idUsuario), desde, hasta);
    }

    // Tareas del equipo (asignadas o no) que se ven en el calendario entre desde y hasta
    @Transactional(readOnly = true)
    public List<TareaData> tareasEquipoEnPeriodo(Long idEquipo, LocalDate desde, LocalDate hasta) {
        return enCalendario(allTareasEquipo(idEquipo), desde, hasta);
    }

    // Las tareas que ocupan algún día entre desde y hasta, sin las descartadas: no son trabajo de nadie
    private List<TareaData> enCalendario(List<TareaData> tareas, LocalDate desde, LocalDate hasta) {
        return tareas.stream()
                .filter(tarea -> tarea.getEstado() != EstadoTareaEnum.DESCARTADA)
                .filter(tarea -> tarea.seSolapaCon(desde, hasta))
                .collect(Collectors.toList());
    }

    // Comprueba que una tarea con esa recurrencia y esas fechas es válida: si se repite, necesita
    // al menos una fecha, que es la que avanza en cada repetición. Los controladores la usan
    // antes de crear o modificar una tarea, igual que compruebaFechas.
    public void compruebaRecurrencia(RecurrenciaTareaEnum recurrencia, LocalDate fechaInicio, LocalDate fechaFin) {
        if (recurrencia != null && fechaInicio == null && fechaFin == null) {
            throw new TareaServiceException("tarea.error.recurrenciaSinFechas", args());
        }
    }

    // Hace que la tarea se repita con esa recurrencia (null: deja de repetirse). Usa las fechas
    // que ya tiene la tarea, así que hay que asignarle antes las fechas (asignaFechas).
    @Transactional
    public TareaData asignaRecurrencia(Long idTarea, RecurrenciaTareaEnum recurrencia) {
        logger.debug("Asignando la recurrencia " + recurrencia + " a la tarea " + idTarea);
        Tarea tarea = tareaRepository.findById(idTarea).orElse(null);
        if (tarea == null) {
            throw new TareaServiceException("tarea.error.noExiste", args(idTarea));
        }
        compruebaRecurrencia(recurrencia, tarea.getFechaInicio(), tarea.getFechaFin());
        tarea.setRecurrencia(recurrencia);
        tarea = tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }

    // Pone a la tarea exactamente estas categorías (null o vacío: ninguna); los ids null se ignoran.
    // Cada categoría tiene que ser del mismo propietario que la tarea: del equipo si es una
    // tarea de equipo, o del usuario si es una tarea personal. Si alguna no vale, no se cambia nada.
    @Transactional
    public TareaData asignaCategorias(Long idTarea, Collection<Long> idsCategorias) {
        logger.debug("Asignando las categorías " + idsCategorias + " a la tarea " + idTarea);
        Tarea tarea = tareaRepository.findById(idTarea).orElse(null);
        if (tarea == null) {
            throw new TareaServiceException("tarea.error.noExiste", args(idTarea));
        }

        Set<Categoria> categorias = new HashSet<>();
        if (idsCategorias != null) {
            for (Long idCategoria : idsCategorias) {
                if (idCategoria == null) {
                    continue;
                }
                Categoria categoria = categoriaRepository.findById(idCategoria).orElse(null);
                if (categoria == null) {
                    throw new TareaServiceException("categoria.error.noExiste", args(idCategoria));
                }
                boolean mismoPropietario = tarea.getEquipo() != null
                        ? categoria.getEquipo() != null && categoria.getEquipo().getId().equals(tarea.getEquipo().getId())
                        : categoria.getUsuario() != null && tarea.getUsuario() != null
                            && categoria.getUsuario().getId().equals(tarea.getUsuario().getId());
                if (!mismoPropietario) {
                    throw new TareaServiceException("categoria.error.noSePuedeUsar", args(idCategoria, idTarea));
                }
                categorias.add(categoria);
            }
        }

        tarea.getCategorias().clear();
        tarea.getCategorias().addAll(categorias);
        tarea = tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }
}
