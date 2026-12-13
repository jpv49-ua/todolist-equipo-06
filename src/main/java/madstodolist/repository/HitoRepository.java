package madstodolist.repository;

import madstodolist.model.Hito;
import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface HitoRepository extends CrudRepository<Hito, Long> {
    List<Hito> findByEquipoId(Long equipoId);
}
