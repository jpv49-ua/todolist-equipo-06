package madstodolist.service;

import madstodolist.model.EstadoTareaEnum;
import madstodolist.model.PrioridadTareaEnum;
import madstodolist.model.Tarea;
import madstodolist.repository.TareaRepository;
import madstodolist.model.Usuario;
import madstodolist.repository.UsuarioRepository;
import madstodolist.dto.TareaData;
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

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
import java.util.Collection;

import java.util.stream.Collectors;


@Service
public class TareaService {

    Logger logger = LoggerFactory.getLogger(TareaService.class);

    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private TareaRepository tareaRepository;
    @Autowired
    private ModelMapper modelMapper;
    @Autowired
    private EquipoRepository equipoRepository;
    @Autowired
    private CategoriaRepository categoriaRepository;

    @Transactional
    public TareaData nuevaTareaUsuario(Long idUsuario, String tituloTarea) {
        logger.debug("Añadiendo tarea " + tituloTarea + " al usuario " + idUsuario);
        Usuario usuario = usuarioRepository.findById(idUsuario).orElse(null);
        if (usuario == null) {
            throw new TareaServiceException("Usuario " + idUsuario + " no existe al crear tarea " + tituloTarea);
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
        logger.debug("Añadiendo tarea " + tituloTarea + " al equipo " + idEquipo);
        if (tituloTarea == null || tituloTarea.trim().isEmpty()) {
            throw new TareaServiceException("El título de la tarea no puede estar vacío");
        }
        Equipo equipo = equipoRepository.findById(idEquipo).orElse(null);
        if (equipo == null) {
            throw new TareaServiceException("Equipo " + idEquipo + " no existe al crear tarea " + tituloTarea);
        }
        Tarea tarea = new Tarea(equipo, tituloTarea.trim());
        if (idResponsable != null) {
            Usuario responsable = usuarioRepository.findById(idResponsable).orElse(null);
            if (responsable == null) {
                throw new TareaServiceException("Usuario " + idResponsable + " no existe al crear tarea " + tituloTarea);
            }
            if (!equipo.getUsuarios().contains(responsable)) {
                throw new TareaServiceException("Usuario " + idResponsable + " no pertenece al equipo " + idEquipo);
            }
            tarea.setUsuario(responsable);
        }
        if (idCreador != null) {
            usuarioRepository.findById(idCreador).ifPresent(tarea::setCreadaPor);
        }
        tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }

    @Transactional(readOnly = true)
    public List<TareaData> allTareasEquipo(Long idEquipo) {

        //logger.debug("Devolviendo todas las tareas del equipo " + idEquipo);

        if(!equipoRepository.findById(idEquipo).isPresent()) {

            throw new TareaServiceException("Equipo " + idEquipo + " no existe al listar tareas");
        }

        return tareaRepository.findByEquipoIdOrderByIdAsc(idEquipo).stream()
                .map(tarea -> modelMapper.map(tarea, TareaData.class))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<TareaData> allTareasUsuario(Long idUsuario) {
        //logger.debug("Devolviendo las tareas personales del usuario " + idUsuario);

        if(!usuarioRepository.findById(idUsuario).isPresent()) {

            throw new TareaServiceException("Usuario " + idUsuario + " no existe al listar tareas ");
        }

        return tareaRepository.findByUsuarioIdAndEquipoIsNullOrderByIdAsc(idUsuario).stream()
                .map(tarea -> modelMapper.map(tarea, TareaData.class))
                .collect(Collectors.toList());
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
            throw new TareaServiceException("No existe tarea con id " + idTarea);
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
            throw new TareaServiceException("La descripción no puede estar vacía");
        }
        Tarea tarea = tareaRepository.findById(idTarea).orElse(null);
        if (tarea == null) {
            throw new TareaServiceException("No existe tarea con id " + idTarea);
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
            throw new TareaServiceException("No existe tarea con id " + idTarea);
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
            throw new TareaServiceException("No existe tarea con id " + idTarea);
        }
        TareaData copia = modelMapper.map(tarea, TareaData.class);
        tareaRepository.delete(tarea);
        return copia;
    }

    // Vuelve a crear una tarea borrada a partir de la copia que devolvió borraTarea.
    // La tarea recuperada tiene un id nuevo, y conserva título, descripción, estado, destacada, prioridad, fechas, creador y fecha de creación.
    // Si alguna de sus categorías ya no existe, vuelve sin ella; si era de un equipo y el responsable
    // ya no es miembro, vuelve sin asignar. Si su usuario o su equipo ya no existen, no se puede recuperar.
    @Transactional
    public TareaData restauraTarea(TareaData copia) {
        logger.debug("Recuperando la tarea borrada " + copia.getTitulo());
        Tarea tarea;
        if (copia.getEquipoId() == null) {
            Usuario usuario = copia.getUsuarioId() == null ? null
                    : usuarioRepository.findById(copia.getUsuarioId()).orElse(null);
            if (usuario == null) {
                throw new TareaServiceException("El usuario de la tarea " + copia.getTitulo() + " ya no existe");
            }
            tarea = new Tarea(usuario, copia.getTitulo());
        } else {
            Equipo equipo = equipoRepository.findById(copia.getEquipoId()).orElse(null);
            if (equipo == null) {
                throw new TareaServiceException("El equipo de la tarea " + copia.getTitulo() + " ya no existe");
            }
            tarea = new Tarea(equipo, copia.getTitulo());
            if (copia.getUsuarioId() != null) {
                equipo.getUsuarios().stream()
                        .filter(u -> u.getId().equals(copia.getUsuarioId()))
                        .findFirst()
                        .ifPresent(tarea::setUsuario);
            }
        }
        tarea.setDescripcion(copia.getDescripcion());
        if (copia.getEstado() != null) {
            tarea.setEstado(copia.getEstado());
        }
        tarea.setDestacada(copia.isDestacada());
        if (copia.getPrioridad() != null) {
            tarea.setPrioridad(copia.getPrioridad());
        }
        tarea.setFechaInicio(copia.getFechaInicio());
        tarea.setFechaFin(copia.getFechaFin());
        tarea.setCreadaEn(copia.getCreadaEn());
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
            throw new TareaServiceException("No existe tarea o usuario id");
        }
        return usuario.getTareas().contains(tarea);
    }

    // Modifica el título y el responsable de una tarea de equipo.
    // El nuevo responsable debe pertenecer al equipo de la tarea.
    @Transactional
    public TareaData modificaTareaEquipo(Long idTarea, String nuevoTitulo, Long idResponsable) {

        //logger.debug("Modificando la tarea de equipo " + idTarea);

        if(nuevoTitulo == null || nuevoTitulo.trim().isEmpty()) {

            throw new TareaServiceException("El título de la tarea no puede estar vacío");
        }

        Tarea tarea = tareaRepository.findById(idTarea).orElse(null);
        if(tarea == null) {

            throw new TareaServiceException("No existe tarea con id " + idTarea);
        }

        Equipo equipo = tarea.getEquipo();
        if(equipo == null) {

            throw new TareaServiceException("La tarea " + idTarea + " no pertenece a ningún equipo");
        }

        tarea.setTitulo(nuevoTitulo.trim());

        if (idResponsable == null) {

            // La tarea se queda sin asignar
            tarea.setUsuario(null);
        } else {

            Usuario responsable = usuarioRepository.findById(idResponsable).orElse(null);
            if(responsable == null) {

                throw new TareaServiceException("Usuario " + idResponsable + " no existe");
            }
            if(!equipo.getUsuarios().contains(responsable)) {

                throw new TareaServiceException("Usuario " + idResponsable + " no pertenece al equipo " + equipo.getId());
            }

            tarea.setUsuario(responsable);
        }

        tarea = tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }

    @Transactional
    public TareaData cambiaEstadoTarea(Long idTarea, EstadoTareaEnum nuevoEstado) {
        logger.debug("Cambiando el estado de la tarea " + idTarea + " a " + nuevoEstado);

        if (nuevoEstado == null) {
            throw new TareaServiceException("El estado de la tarea no puede ser nulo");
        }

        Tarea tarea = tareaRepository.findById(idTarea).orElse(null);
        if (tarea == null) {
            throw new TareaServiceException("No existe tarea con id " + idTarea);
        }
        tarea.setEstado(nuevoEstado);
        tarea = tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }

    // Tareas del equipo de una categoría. Si idCategoria es null, todas.
    @Transactional(readOnly = true)
    public List<TareaData> allTareasEquipo(Long idEquipo, Long idCategoria) {
        if (idCategoria == null) {
            return allTareasEquipo(idEquipo);
        }
        if (!equipoRepository.findById(idEquipo).isPresent()) {
            throw new TareaServiceException("Equipo " + idEquipo + " no existe al listar tareas");
        }
        return tareaRepository.findByEquipoIdAndCategoriasIdOrderByIdAsc(idEquipo, idCategoria).stream()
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
            throw new TareaServiceException("Usuario " + idUsuario + " no existe al listar tareas ");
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

    // Como la anterior, y además solo las tareas del estado indicado.
    // Si estado es null no se filtra por estado. Si se pide un estado, se muestran
    // sus tareas aunque estén hechas o descartadas y no se haya pedido verlas.
    @Transactional(readOnly = true)
    public List<TareaData> allTareasUsuario(Long idUsuario, Long idCategoria, boolean soloDestacadas,
                                            boolean verCompletadas, EstadoTareaEnum estado) {
        return filtraEstado(allTareasUsuario(idUsuario, idCategoria, soloDestacadas, verCompletadas || estado != null),
                estado);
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

    // Marca la tarea como destacada o le quita la marca. Recibe el valor nuevo
    // (no lo alterna), así que repetir la petición no deshace el cambio.
    @Transactional
    public TareaData cambiaDestacada(Long idTarea, boolean destacada) {
        logger.debug("Cambiando destacada de la tarea " + idTarea + " a " + destacada);
        Tarea tarea = tareaRepository.findById(idTarea).orElse(null);
        if (tarea == null) {
            throw new TareaServiceException("No existe tarea con id " + idTarea);
        }
        tarea.setDestacada(destacada);
        tarea = tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }

    // Cambia la prioridad de la tarea. Toda tarea tiene prioridad, así que no puede ser null.
    @Transactional
    public TareaData asignaPrioridad(Long idTarea, PrioridadTareaEnum prioridad) {
        logger.debug("Asignando la prioridad " + prioridad + " a la tarea " + idTarea);
        if (prioridad == null) {
            throw new TareaServiceException("La prioridad de la tarea no puede ser nula");
        }
        Tarea tarea = tareaRepository.findById(idTarea).orElse(null);
        if (tarea == null) {
            throw new TareaServiceException("No existe tarea con id " + idTarea);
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
            throw new TareaServiceException("La fecha de fin no puede ser anterior a la de inicio");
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
            throw new TareaServiceException("No existe tarea con id " + idTarea);
        }
        tarea.setFechaInicio(fechaInicio);
        tarea.setFechaFin(fechaFin);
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
            throw new TareaServiceException("No existe tarea con id " + idTarea);
        }

        Set<Categoria> categorias = new HashSet<>();
        if (idsCategorias != null) {
            for (Long idCategoria : idsCategorias) {
                if (idCategoria == null) {
                    continue;
                }
                Categoria categoria = categoriaRepository.findById(idCategoria).orElse(null);
                if (categoria == null) {
                    throw new TareaServiceException("No existe categoría con id " + idCategoria);
                }
                boolean mismoPropietario = tarea.getEquipo() != null
                        ? categoria.getEquipo() != null && categoria.getEquipo().getId().equals(tarea.getEquipo().getId())
                        : categoria.getUsuario() != null && tarea.getUsuario() != null
                            && categoria.getUsuario().getId().equals(tarea.getUsuario().getId());
                if (!mismoPropietario) {
                    throw new TareaServiceException("La categoría " + idCategoria + " no se puede usar en la tarea " + idTarea);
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
