package madstodolist.service;

import madstodolist.dto.HitoData;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.model.Equipo;
import madstodolist.model.Hito;
import madstodolist.model.Tarea;
import madstodolist.repository.EquipoRepository;
import madstodolist.repository.HitoRepository;
import madstodolist.repository.TareaRepository;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

// Hitos de los equipos (como los milestones de GitHub). Los gestiona cualquier miembro
// (eso lo comprueba el controlador).
@Service
public class HitoService {

    @Autowired
    private HitoRepository hitoRepository;

    @Autowired
    private EquipoRepository equipoRepository;

    @Autowired
    private TareaRepository tareaRepository;

    @Autowired
    private ModelMapper modelMapper;

    // Primero los abiertos; después por fecha límite (los que no tienen, al final) y por nombre
    private static final Comparator<HitoData> ORDEN = Comparator
            .comparing(HitoData::isCerrado)
            .thenComparing(HitoData::getFechaLimite, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(HitoData::getNombre, String.CASE_INSENSITIVE_ORDER);

    private HitoData aData(Hito hito) {
        HitoData data = modelMapper.map(hito, HitoData.class);
        data.setEquipoId(hito.getEquipo().getId());
        List<Tarea> tareas = tareaRepository.findByHitoId(hito.getId()).stream()
                .filter(t -> t.getEstado() != EstadoTareaEnum.DESCARTADA)
                .collect(Collectors.toList());
        data.setNumTareas(tareas.size());
        data.setNumHechas((int) tareas.stream().filter(t -> t.getEstado() == EstadoTareaEnum.DONE).count());
        return data;
    }

    private Hito hito(Long idHito) {
        Hito hito = idHito == null ? null : hitoRepository.findById(idHito).orElse(null);
        if (hito == null) {
            throw new HitoServiceException("No existe el hito " + idHito);
        }
        return hito;
    }

    private static String nombreValido(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            throw new HitoServiceException("El nombre del hito no puede estar vacío");
        }
        if (Textos.excede(nombre, Textos.MAX_NOMBRE)) {
            throw new HitoServiceException("El nombre del hito no puede tener más de "
                    + Textos.MAX_NOMBRE + " caracteres");
        }
        return nombre.trim();
    }

    // La descripción, opcional, del hito
    private static String textoOpcional(String texto) {
        if (Textos.excede(texto, Textos.MAX_DESCRIPCION)) {
            throw new HitoServiceException("La descripción del hito no puede tener más de "
                    + Textos.MAX_DESCRIPCION + " caracteres");
        }
        return texto == null || texto.isBlank() ? null : texto.trim();
    }

    @Transactional
    public HitoData nuevoHito(Long idEquipo, String nombre, String descripcion, LocalDate fechaLimite) {
        Equipo equipo = idEquipo == null ? null : equipoRepository.findById(idEquipo).orElse(null);
        if (equipo == null) {
            throw new HitoServiceException("No existe el equipo " + idEquipo);
        }
        Hito hito = new Hito(equipo, nombreValido(nombre));
        hito.setDescripcion(textoOpcional(descripcion));
        hito.setFechaLimite(fechaLimite);
        // En un equipo conectado a GitHub, el hito nuevo tiene que crear su milestone
        hito.setGithubPendiente(equipo.getGithubRepo() != null);
        return aData(hitoRepository.save(hito));
    }

    @Transactional
    public HitoData modificaHito(Long idHito, String nombre, String descripcion, LocalDate fechaLimite) {
        Hito hito = hito(idHito);
        hito.setNombre(nombreValido(nombre));
        hito.setDescripcion(textoOpcional(descripcion));
        hito.setFechaLimite(fechaLimite);
        return aData(hitoRepository.save(hito));
    }

    @Transactional
    public HitoData cambiaCerrado(Long idHito, boolean cerrado) {
        Hito hito = hito(idHito);
        hito.setCerrado(cerrado);
        return aData(hitoRepository.save(hito));
    }

    // Borra el hito. Sus tareas no se borran: se quedan sin hito.
    @Transactional
    public void borraHito(Long idHito) {
        Hito hito = hito(idHito);
        tareaRepository.findByHitoId(idHito).forEach(t -> t.setHito(null));
        hitoRepository.delete(hito);
    }

    @Transactional(readOnly = true)
    public HitoData findById(Long idHito) {
        return aData(hito(idHito));
    }

    @Transactional(readOnly = true)
    public List<HitoData> hitosEquipo(Long idEquipo) {
        return hitoRepository.findByEquipoId(idEquipo).stream().map(this::aData).sorted(ORDEN)
                .collect(Collectors.toList());
    }

    // Los que se pueden elegir en el formulario de una tarea
    @Transactional(readOnly = true)
    public List<HitoData> hitosAbiertosEquipo(Long idEquipo) {
        return hitosEquipo(idEquipo).stream().filter(h -> !h.isCerrado()).collect(Collectors.toList());
    }
}
