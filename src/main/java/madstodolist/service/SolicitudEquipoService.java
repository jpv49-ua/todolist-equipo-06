package madstodolist.service;

import madstodolist.dto.SolicitudEquipoData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoSolicitudEnum;
import madstodolist.model.Equipo;
import madstodolist.model.SolicitudEquipo;
import madstodolist.model.Usuario;
import madstodolist.repository.EquipoRepository;
import madstodolist.repository.SolicitudEquipoRepository;
import madstodolist.repository.UsuarioRepository;
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class SolicitudEquipoService {

    @Autowired
    SolicitudEquipoRepository solicitudEquipoRepository;

    @Autowired
    EquipoRepository equipoRepository;

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    EquipoService equipoService;

    @Autowired
    private ModelMapper modelMapper;

    //Un usuario pide al líder que le deje entrar en un equipo privado
    @Transactional
    public SolicitudEquipoData solicitarAcceso(Long idEquipo, Long idUsuario) {
        Equipo equipo = equipoRepository.findById(idEquipo).orElse(null);
        if (equipo == null) {
            throw new SolicitudEquipoServiceException("Equipo " + idEquipo + " no existe");
        }
        Usuario usuario = usuarioRepository.findById(idUsuario).orElse(null);
        if (usuario == null) {
            throw new SolicitudEquipoServiceException("Usuario " + idUsuario + " no existe");
        }
        if (equipo.getPassword() == null || equipo.getPassword().isEmpty()) {
            throw new SolicitudEquipoServiceException("El equipo " + idEquipo
                    + " es público, no hace falta solicitar acceso");
        }
        if (equipo.getUsuarios().stream().anyMatch(u -> u.getId().equals(idUsuario))) {
            throw new SolicitudEquipoServiceException("Ya perteneces a este equipo");
        }
        if (solicitudEquipoRepository
                .findByEquipoIdAndUsuarioIdAndEstado(idEquipo, idUsuario, EstadoSolicitudEnum.PENDIENTE)
                .isPresent()) {
            throw new SolicitudEquipoServiceException("Ya tienes una solicitud pendiente en este equipo");
        }
        SolicitudEquipo solicitud = new SolicitudEquipo(equipo, usuario);
        solicitudEquipoRepository.save(solicitud);
        return aSolicitudData(solicitud);
    }

    @Transactional(readOnly = true)
    public List<SolicitudEquipoData> solicitudesPendientes(Long idEquipo) {
        return solicitudEquipoRepository
                .findByEquipoIdAndEstadoOrderByIdAsc(idEquipo, EstadoSolicitudEnum.PENDIENTE)
                .stream()
                .map(this::aSolicitudData)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public boolean tieneSolicitudPendiente(Long idEquipo, Long idUsuario) {
        return solicitudEquipoRepository
                .findByEquipoIdAndUsuarioIdAndEstado(idEquipo, idUsuario, EstadoSolicitudEnum.PENDIENTE)
                .isPresent();
    }

    //El líder acepta la solicitud --> el usuario entra en el equipo
    @Transactional
    public void aceptarSolicitud(Long idSolicitud) {
        SolicitudEquipo solicitud = recuperarPendiente(idSolicitud);
        solicitud.setEstado(EstadoSolicitudEnum.ACEPTADA);
        equipoService.añadirUsuarioAEquipo(solicitud.getEquipo().getId(), solicitud.getUsuario().getId());
    }

    @Transactional
    public void rechazarSolicitud(Long idSolicitud) {
        recuperarPendiente(idSolicitud).setEstado(EstadoSolicitudEnum.RECHAZADA);
    }

    // Devuelve el equipo al que pertenece una solicitud
    @Transactional(readOnly = true)
    public Long equipoDeSolicitud(Long idSolicitud) {
        SolicitudEquipo solicitud = solicitudEquipoRepository.findById(idSolicitud).orElse(null);
        return solicitud == null ? null : solicitud.getEquipo().getId();
    }

    //Ids de los equipos en los que el usuario ya ha pedido entrar y sigue esperando
    @Transactional(readOnly = true)
    public Set<Long> equiposSolicitadosPor(Long idUsuario) {
        return solicitudEquipoRepository
                .findByUsuarioIdAndEstado(idUsuario, EstadoSolicitudEnum.PENDIENTE)
                .stream()
                .map(s -> s.getEquipo().getId())
                .collect(Collectors.toSet());
    }

    private SolicitudEquipo recuperarPendiente(Long idSolicitud) {
        SolicitudEquipo solicitud = solicitudEquipoRepository.findById(idSolicitud).orElse(null);
        if (solicitud == null) {
            throw new SolicitudEquipoServiceException("Solicitud " + idSolicitud + " no existe");
        }
        if (solicitud.getEstado() != EstadoSolicitudEnum.PENDIENTE) {
            throw new SolicitudEquipoServiceException("La solicitud " + idSolicitud + " ya está resuelta");
        }
        return solicitud;
    }

    private SolicitudEquipoData aSolicitudData(SolicitudEquipo solicitud) {
        SolicitudEquipoData data = new SolicitudEquipoData();
        data.setId(solicitud.getId());
        data.setEquipoId(solicitud.getEquipo().getId());
        data.setEstado(solicitud.getEstado().getDescripcion());
        data.setUsuario(modelMapper.map(solicitud.getUsuario(), UsuarioData.class));
        return data;
    }
}