package madstodolist.model;

import javax.persistence.*;
import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

// Hito de un equipo (como un milestone de GitHub): agrupa tareas del equipo que hay que
// terminar para una fecha límite opcional. Se puede cerrar y volver a abrir.
@Entity
@Table(name = "hitos")
public class Hito implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    private String nombre;

    @Column(columnDefinition = "text")
    private String descripcion;

    @Column(name = "fecha_limite")
    private LocalDate fechaLimite;

    @Column(nullable = false, columnDefinition = "boolean not null default false")
    private boolean cerrado = false;

    @NotNull
    @ManyToOne
    @JoinColumn(name = "equipo_id")
    private Equipo equipo;

    // Número del milestone en GitHub, si el equipo está conectado a un repositorio
    @Column(name = "github_milestone")
    private Integer githubMilestone;

    // Constructor vacío necesario para JPA/Hibernate.
    public Hito() {}

    public Hito(Equipo equipo, String nombre) {
        this.equipo = equipo;
        this.nombre = nombre;
    }

    public Long getId() { return id; }

    public void setId(Long id) { this.id = id; }

    public String getNombre() { return nombre; }

    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getDescripcion() { return descripcion; }

    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }

    public LocalDate getFechaLimite() { return fechaLimite; }

    public void setFechaLimite(LocalDate fechaLimite) { this.fechaLimite = fechaLimite; }

    public boolean isCerrado() { return cerrado; }

    public void setCerrado(boolean cerrado) { this.cerrado = cerrado; }

    public Equipo getEquipo() { return equipo; }

    public void setEquipo(Equipo equipo) { this.equipo = equipo; }

    public Integer getGithubMilestone() { return githubMilestone; }

    public void setGithubMilestone(Integer githubMilestone) { this.githubMilestone = githubMilestone; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Hito hito = (Hito) o;
        if (id != null && hito.id != null)
            return Objects.equals(id, hito.id);
        return Objects.equals(nombre, hito.nombre) && Objects.equals(equipo, hito.equipo);
    }

    @Override
    public int hashCode() {
        return Objects.hash(nombre);
    }
}
