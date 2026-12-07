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

import java.text.Normalizer;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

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
        tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }

    // Crea una tarea asociada a un equipo. El responsable es opcional:
    // si es null, la tarea queda sin asignar.
    @Transactional
    public TareaData nuevaTareaEquipo(Long idEquipo, Long idResponsable, String tituloTarea) {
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

    // Cada tarea tiene como máximo un comentario: si ya tenía uno, se sustituye
    @Transactional
    public TareaData guardaComentario(Long idTarea, String comentario) {
        logger.debug("Guardando comentario de la tarea " + idTarea);
        if (comentario == null || comentario.trim().isEmpty()) {
            throw new TareaServiceException("El comentario no puede estar vacío");
        }
        Tarea tarea = tareaRepository.findById(idTarea).orElse(null);
        if (tarea == null) {
            throw new TareaServiceException("No existe tarea con id " + idTarea);
        }
        tarea.setComentario(comentario.trim());
        tarea = tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }

    @Transactional
    public TareaData borraComentario(Long idTarea) {
        logger.debug("Borrando comentario de la tarea " + idTarea);
        Tarea tarea = tareaRepository.findById(idTarea).orElse(null);
        if (tarea == null) {
            throw new TareaServiceException("No existe tarea con id " + idTarea);
        }
        tarea.setComentario(null);
        tarea = tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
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
    // La tarea recuperada tiene un id nuevo, y conserva título, comentario, estado, destacada, prioridad y fechas.
    // Si su categoría ya no existe, vuelve sin categoría; si era de un equipo y el responsable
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
        tarea.setComentario(copia.getComentario());
        if (copia.getEstado() != null) {
            tarea.setEstado(copia.getEstado());
        }
        tarea.setDestacada(copia.isDestacada());
        if (copia.getPrioridad() != null) {
            tarea.setPrioridad(copia.getPrioridad());
        }
        tarea.setFechaInicio(copia.getFechaInicio());
        tarea.setFechaFin(copia.getFechaFin());
        if (copia.getCategoriaId() != null) {
            categoriaRepository.findById(copia.getCategoriaId()).ifPresent(tarea::setCategoria);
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
        return tareaRepository.findByEquipoIdAndCategoriaIdOrderByIdAsc(idEquipo, idCategoria).stream()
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
        return tareaRepository.findByUsuarioIdAndEquipoIsNullAndCategoriaIdOrderByIdAsc(idUsuario, idCategoria).stream()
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

    // Como la anterior, y además sin las tareas completadas (estado DONE)
    // salvo que verCompletadas sea true.
    @Transactional(readOnly = true)
    public List<TareaData> allTareasEquipo(Long idEquipo, Long idCategoria, boolean soloDestacadas,
                                           boolean verCompletadas) {
        return filtraCompletadas(allTareasEquipo(idEquipo, idCategoria, soloDestacadas), verCompletadas);
    }

    // Como la anterior, y además sin las tareas completadas (estado DONE)
    // salvo que verCompletadas sea true.
    @Transactional(readOnly = true)
    public List<TareaData> allTareasUsuario(Long idUsuario, Long idCategoria, boolean soloDestacadas,
                                            boolean verCompletadas) {
        return filtraCompletadas(allTareasUsuario(idUsuario, idCategoria, soloDestacadas), verCompletadas);
    }

    // Como la anterior, y además solo las tareas del estado indicado.
    // Si estado es null no se filtra por estado. Si se pide un estado, se muestran
    // sus tareas aunque estén hechas y no se haya pedido ver las completadas.
    @Transactional(readOnly = true)
    public List<TareaData> allTareasEquipo(Long idEquipo, Long idCategoria, boolean soloDestacadas,
                                           boolean verCompletadas, EstadoTareaEnum estado) {
        return filtraEstado(allTareasEquipo(idEquipo, idCategoria, soloDestacadas, verCompletadas || estado != null),
                estado);
    }

    // Como la anterior, y además solo las tareas con el texto buscado en el título o en
    // el comentario, sin distinguir mayúsculas ni tildes. Si buscar es null o se queda
    // vacío al quitarle los espacios de los extremos, no se filtra por texto.
    @Transactional(readOnly = true)
    public List<TareaData> allTareasEquipo(Long idEquipo, Long idCategoria, boolean soloDestacadas,
                                           boolean verCompletadas, EstadoTareaEnum estado, String buscar) {
        return filtraTexto(allTareasEquipo(idEquipo, idCategoria, soloDestacadas, verCompletadas, estado), buscar);
    }

    // Como la anterior, y además solo las tareas del estado indicado.
    // Si estado es null no se filtra por estado. Si se pide un estado, se muestran
    // sus tareas aunque estén hechas y no se haya pedido ver las completadas.
    @Transactional(readOnly = true)
    public List<TareaData> allTareasUsuario(Long idUsuario, Long idCategoria, boolean soloDestacadas,
                                            boolean verCompletadas, EstadoTareaEnum estado) {
        return filtraEstado(allTareasUsuario(idUsuario, idCategoria, soloDestacadas, verCompletadas || estado != null),
                estado);
    }

    // Como la anterior, y además solo las tareas con el texto buscado en el título o en
    // el comentario, sin distinguir mayúsculas ni tildes. Si buscar es null o se queda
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
        return tareas.stream().filter(t -> t.getEstado() != EstadoTareaEnum.DONE).collect(Collectors.toList());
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
                .filter(t -> normaliza(t.getTitulo()).contains(texto) || normaliza(t.getComentario()).contains(texto))
                .collect(Collectors.toList());
    }

    // Pasa el texto a minúsculas y le quita las tildes y demás marcas diacríticas
    // (NFD separa "ó" en "o" + tilde, y \p{M} quita la tilde), para comparar "Camión" con "camion".
    // Un texto null (una tarea sin comentario) se trata como vacío.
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

    // Tareas personales del usuario que se ven en el calendario entre desde y hasta
    @Transactional(readOnly = true)
    public List<TareaData> tareasUsuarioEnPeriodo(Long idUsuario, LocalDate desde, LocalDate hasta) {
        return allTareasUsuario(idUsuario).stream()
                .filter(tarea -> estaEnPeriodo(tarea, desde, hasta))
                .collect(Collectors.toList());
    }

    // Tareas del equipo (asignadas o no) que se ven en el calendario entre desde y hasta
    @Transactional(readOnly = true)
    public List<TareaData> tareasEquipoEnPeriodo(Long idEquipo, LocalDate desde, LocalDate hasta) {
        return allTareasEquipo(idEquipo).stream()
                .filter(tarea -> estaEnPeriodo(tarea, desde, hasta))
                .collect(Collectors.toList());
    }

    // Una tarea ocupa del inicio al fin; si solo tiene una fecha, ocupa ese día, y sin fechas
    // no sale en el calendario. Está en el periodo si los dos intervalos se solapan.
    private boolean estaEnPeriodo(TareaData tarea, LocalDate desde, LocalDate hasta) {
        LocalDate inicio = tarea.getFechaInicio() != null ? tarea.getFechaInicio() : tarea.getFechaFin();
        LocalDate fin = tarea.getFechaFin() != null ? tarea.getFechaFin() : tarea.getFechaInicio();
        return inicio != null && !fin.isBefore(desde) && !inicio.isAfter(hasta);
    }

    // Asigna una categoría a la tarea (o se la quita si idCategoria es null).
    // La categoría tiene que ser del mismo propietario que la tarea: del equipo
    // si es una tarea de equipo, o del usuario si es una tarea personal.
    @Transactional
    public TareaData asignaCategoria(Long idTarea, Long idCategoria) {
        logger.debug("Asignando la categoría " + idCategoria + " a la tarea " + idTarea);
        Tarea tarea = tareaRepository.findById(idTarea).orElse(null);
        if (tarea == null) {
            throw new TareaServiceException("No existe tarea con id " + idTarea);
        }

        Categoria categoria = null;
        if (idCategoria != null) {
            categoria = categoriaRepository.findById(idCategoria).orElse(null);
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
        }

        tarea.setCategoria(categoria);
        tarea = tareaRepository.save(tarea);
        return modelMapper.map(tarea, TareaData.class);
    }
}
