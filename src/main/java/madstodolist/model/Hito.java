package madstodolist.model;

import javax.persistence.*;
import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

// Hito de un equipo (como un milestone de GitHub): agrupa tareas del equipo que hay que
// terminar para una fecha límite opcional. Se puede cerrar y volver a abrir.
@Entity
// Un milestone de GitHub, como mucho en un hito de cada equipo
@Table(name = "hitos", uniqueConstraints = @UniqueConstraint(name = "hitos_equipo_milestone_unico",
        columnNames = {"equipo_id", "github_milestone"}))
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

    // Como en las tareas: updated_at del milestone la última vez que se vio, huella de los campos
    // tal como están en GitHub y si hay que crearlo o reenviarlo
    @Column(name = "github_actualizado_en")
    private java.time.LocalDateTime githubActualizadoEn;
    @Column(name = "github_huella", length = 64)
    private String githubHuella;
    @Column(name = "github_pendiente", nullable = false, columnDefinition = "boolean not null default false")
    private boolean githubPendiente = false;

    // Último cambio (para decidir qué gana si cambia en los dos sitios)
    @Column(name = "actualizado_en", nullable = false, columnDefinition = "timestamp not null default current_timestamp")
    private java.time.LocalDateTime actualizadoEn;

    @Transient
    private boolean cambioDeGitHub = false;

    @PrePersist
    @PreUpdate
    void alCambiar() {
        if (!cambioDeGitHub || actualizadoEn == null) {
            actualizadoEn = java.time.LocalDateTime.now();
        }
    }

    // Cambio que viene de GitHub, hecho allí en esa fecha
    public void cambioDeGitHub(java.time.LocalDateTime cuando) {
        cambioDeGitHub = true;
        actualizadoEn = cuando;
    }

    public java.time.LocalDateTime getActualizadoEn() { return actualizadoEn; }

    public java.time.LocalDateTime getGithubActualizadoEn() { return githubActualizadoEn; }

    public void setGithubActualizadoEn(java.time.LocalDateTime githubActualizadoEn) { this.githubActualizadoEn = githubActualizadoEn; }

    public String getGithubHuella() { return githubHuella; }

    public void setGithubHuella(String githubHuella) { this.githubHuella = githubHuella; }

    public boolean isGithubPendiente() { return githubPendiente; }

    public void setGithubPendiente(boolean githubPendiente) { this.githubPendiente = githubPendiente; }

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
