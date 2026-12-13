package madstodolist.repository;

import madstodolist.model.Equipo;
import org.springframework.data.repository.CrudRepository;

import java.util.List;
import java.util.Optional;

public interface EquipoRepository extends CrudRepository<Equipo, Long> {
    public List<Equipo> findAll();
    // Equipos conectados a un repositorio de GitHub
    Optional<Equipo> findByGithubRepoIgnoreCase(String githubRepo);
    List<Equipo> findByGithubRepoIsNotNull();
}
