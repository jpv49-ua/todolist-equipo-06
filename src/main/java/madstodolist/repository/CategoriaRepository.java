package madstodolist.repository;

import madstodolist.model.Categoria;
import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface CategoriaRepository extends CrudRepository<Categoria, Long> {

    List<Categoria> findByUsuarioIdOrderByNombreAsc(Long usuarioId);
    List<Categoria> findByEquipoIdOrderByNombreAsc(Long equipoId);
    boolean existsByUsuarioIdAndNombreIgnoreCase(Long usuarioId, String nombre);
    boolean existsByEquipoIdAndNombreIgnoreCase(Long equipoId, String nombre);
}
