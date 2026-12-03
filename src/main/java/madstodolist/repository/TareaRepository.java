package madstodolist.repository;

import madstodolist.model.Tarea;
import org.springframework.data.repository.CrudRepository;
import java.util.List;

public interface TareaRepository extends CrudRepository<Tarea, Long> {

    List<Tarea> findByEquipoIdOrderByIdAsc(Long equipoId);
    List<Tarea> findByUsuarioIdAndEquipoIsNullOrderByIdAsc(Long usuarioId);
    List<Tarea> findByUsuarioIdAndEquipoIsNullAndCategoriaIdOrderByIdAsc(Long usuarioId, Long categoriaId);
    List<Tarea> findByEquipoIdAndCategoriaIdOrderByIdAsc(Long equipoId, Long categoriaId);
    List<Tarea> findByCategoriaId(Long categoriaId);
}
