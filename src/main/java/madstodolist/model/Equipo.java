package madstodolist.model;

import javax.persistence.*;
import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

@Entity
@Table(name = "equipos")
public class Equipo  implements Serializable {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @NotNull
    private String nombre;

    //Hash BCrypt de la contraseña del equipo --> null o vacío => equipo público, cualquiera puede unirse.
    private String password;

    // Máximo de tareas en progreso a la vez (como el límite de una columna del tablero de
    // GitHub). Solo avisa al superarlo, no lo impide. null: sin límite.
    @Column(name = "limite_en_progreso")
    private Integer limiteEnProgreso;

    // Repositorio de GitHub con el que se sincronizan las tareas («dueño/nombre»; null: sin
    // conectar) y cuándo se trajeron por última vez sus cambios. Cada repositorio, en un solo equipo.
    @Column(name = "github_repo", length = 140, unique = true)
    private String githubRepo;
    @Column(name = "github_sincronizado_en")
    private LocalDateTime githubSincronizadoEn;

    // Tablero de GitHub Projects (opcional) con el que se sincronizan el estado, las fechas y la prioridad
    @Embedded
    private madstodolist.github.TableroGitHub tableroGitHub;

    // Declaramos el tipo de recuperación como LAZY.
    // No haría falta porque es el tipo por defecto en una
    // relación a muchos.
    // Al recuperar un equipo NO SE RECUPERA AUTOMÁTICAMENTE
    // la lista de usuarios. Sólo se recupera cuando se accede al
    // atributo 'usuarios'; entonces se genera una query en la
    // BD que devuelve todos los usuarios del equipo y rellena el
    // atributo.
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "equipo_usuario",
            joinColumns = { @JoinColumn(name = "fk_equipo") },
            inverseJoinColumns = {@JoinColumn(name = "fk_usuario")})
    Set<Usuario> usuarios = new HashSet<>();

    public Equipo() { }

    public String getGithubRepo() { return githubRepo; }

    public void setGithubRepo(String githubRepo) { this.githubRepo = githubRepo; }

    public LocalDateTime getGithubSincronizadoEn() { return githubSincronizadoEn; }

    // null si no tiene (Hibernate lo deja a null si todas sus columnas lo están)
    public madstodolist.github.TableroGitHub getTableroGitHub() {
        return tableroGitHub == null || tableroGitHub.getProyectoId() == null ? null : tableroGitHub;
    }

    public void setTableroGitHub(madstodolist.github.TableroGitHub tableroGitHub) { this.tableroGitHub = tableroGitHub; }

    public void setGithubSincronizadoEn(LocalDateTime githubSincronizadoEn) { this.githubSincronizadoEn = githubSincronizadoEn; }


    public Equipo(String nombre) {
        this.nombre = nombre;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public Integer getLimiteEnProgreso() {
        return limiteEnProgreso;
    }

    public void setLimiteEnProgreso(Integer limiteEnProgreso) {
        this.limiteEnProgreso = limiteEnProgreso;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Set<Usuario> getUsuarios() {
        return usuarios;
    }

    public void setUsuarios(Set<Usuario> usuarios) {
        this.usuarios = usuarios;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public void addUsuario(Usuario usuario) {
        // Hay que actualiar ambas colecciones, porque
        // JPA/Hibernate no lo hace automáticamente
        this.getUsuarios().add(usuario);
        usuario.getEquipos().add(this);
    }

    public void removeUsuario(Usuario usuario) {
        // Hay que actualizar ambas colecciones, porque
        // JPA/Hibernate no lo hace automáticamente
        this.getUsuarios().remove(usuario);
        usuario.getEquipos().remove(this);
    }

    //Líder del equipo --> quien lo creó, o a quien se le haya cedido.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "administrador_id")
    private Usuario administrador;

    public Usuario getAdministrador() {
        return administrador;
    }

    public void setAdministrador(Usuario administrador) {
        this.administrador = administrador;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Equipo equipo = (Equipo) o;
        if (id != null && equipo.id != null)
            // Si tenemos los ID, comparamos por ID
            return Objects.equals(id, equipo.id);
        // si no comparamos por campos obligatorios
        return nombre.equals(equipo.nombre);
    }

    @Override
    public int hashCode() {
        // Generamos un hash basado en los campos obligatorios
        return Objects.hash(nombre);
    }

}
