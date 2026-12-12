package madstodolist.repository;

import madstodolist.model.Tarea;
import org.springframework.data.repository.CrudRepository;
import java.util.List;

public interface TareaRepository extends CrudRepository<Tarea, Long> {

    List<Tarea> findByEquipoIdOrderByIdAsc(Long equipoId);
    // Tareas de equipo de las que el usuario es uno de los responsables
    List<Tarea> findByResponsablesIdAndEquipoIsNotNull(Long usuarioId);
    List<Tarea> findByUsuarioIdAndEquipoIsNullOrderByIdAsc(Long usuarioId);
    List<Tarea> findByUsuarioIdAndEquipoIsNullAndCategoriasIdOrderByIdAsc(Long usuarioId, Long categoriaId);
    List<Tarea> findByEquipoIdAndCategoriasIdOrderByIdAsc(Long equipoId, Long categoriaId);
    List<Tarea> findByHitoId(Long hitoId);
    List<Tarea> findByCategoriasId(Long categoriaId);
    // Tareas de un equipo sincronizadas con una issue de GitHub
    List<Tarea> findByEquipoIdAndGithubIssueIsNotNull(Long equipoId);
}
