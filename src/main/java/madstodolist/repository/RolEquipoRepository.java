package madstodolist.repository;

import madstodolist.model.RolEquipo;
import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface RolEquipoRepository extends CrudRepository<RolEquipo, Long> {

    List<RolEquipo> findByEquipoIdOrderByNombreAsc(Long equipoId);

    //Comprueba que no se repite el nombre dentro del mismo equipo
    boolean existsByEquipoIdAndNombreIgnoreCase(Long equipoId, String nombre);
}