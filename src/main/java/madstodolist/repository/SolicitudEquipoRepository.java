package madstodolist.repository;

import madstodolist.model.EstadoSolicitudEnum;
import madstodolist.model.SolicitudEquipo;
import org.springframework.data.repository.CrudRepository;

import java.util.List;
import java.util.Optional;

public interface SolicitudEquipoRepository extends CrudRepository<SolicitudEquipo, Long> {

    List<SolicitudEquipo> findByEquipoIdAndEstadoOrderByIdAsc(Long equipoId, EstadoSolicitudEnum estado);

    Optional<SolicitudEquipo> findByEquipoIdAndUsuarioIdAndEstado(Long equipoId, Long usuarioId,
                                                                  EstadoSolicitudEnum estado);

    List<SolicitudEquipo> findByEquipoId(Long equipoId);

    //Equipos en los que este usuario tiene una solicitud sin resolver
    List<SolicitudEquipo> findByUsuarioIdAndEstado(Long usuarioId, EstadoSolicitudEnum estado);
}