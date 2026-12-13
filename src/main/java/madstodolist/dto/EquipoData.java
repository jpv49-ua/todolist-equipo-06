package madstodolist.dto;

import java.util.Objects;

public class EquipoData {
    private Long id;
    private String nombre;
    private Long administradorId;
    private String administradorNombre;
    private boolean privado;
    // Límite de tareas en progreso (null: sin límite)
    private Integer limiteEnProgreso;
    // Repositorio de GitHub conectado («dueño/nombre»; null: sin conectar)
    private String githubRepo;
    private java.time.LocalDateTime githubSincronizadoEn;
    // Dirección del tablero de GitHub Projects (null: sin tablero)
    private String githubProyecto;

    public String getGithubProyecto() { return githubProyecto; }

    public void setGithubProyecto(String githubProyecto) { this.githubProyecto = githubProyecto; }

    public String getGithubRepo() { return githubRepo; }

    public void setGithubRepo(String githubRepo) { this.githubRepo = githubRepo; }

    public java.time.LocalDateTime getGithubSincronizadoEn() { return githubSincronizadoEn; }

    public void setGithubSincronizadoEn(java.time.LocalDateTime githubSincronizadoEn) { this.githubSincronizadoEn = githubSincronizadoEn; }

    // Dirección del repositorio en GitHub
    public String getGithubUrl() { return githubRepo == null ? null : "https://github.com/" + githubRepo; }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getId() {
        return id;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getNombre() {
        return nombre;
    }

    public Long getAdministradorId() {
        return administradorId;
    }

    public void setAdministradorId(Long administradorId) {
        this.administradorId = administradorId;
    }

    public String getAdministradorNombre() {
        return administradorNombre;
    }

    public void setAdministradorNombre(String administradorNombre) {
        this.administradorNombre = administradorNombre;
    }

    public Integer getLimiteEnProgreso() {
        return limiteEnProgreso;
    }

    public void setLimiteEnProgreso(Integer limiteEnProgreso) {
        this.limiteEnProgreso = limiteEnProgreso;
    }

    public boolean isPrivado() {
        return privado;
    }

    public void setPrivado(boolean privado) {
        this.privado = privado;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        EquipoData equipo = (EquipoData) o;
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
