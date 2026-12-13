package madstodolist.repository;

import madstodolist.model.Usuario;
import org.springframework.data.repository.CrudRepository;

import java.util.Optional;

public interface UsuarioRepository extends CrudRepository<Usuario, Long> {
    Optional<Usuario> findByEmail(String s);
    boolean existsByAdminTrue();
    // Los usuarios de GitHub no distinguen mayúsculas
    Optional<Usuario> findByGithubLoginIgnoreCase(String githubLogin);
}
