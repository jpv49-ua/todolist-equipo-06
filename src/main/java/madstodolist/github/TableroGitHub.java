package madstodolist.github;

import javax.persistence.Column;
import javax.persistence.Embeddable;

// Tablero de GitHub Projects de un equipo conectado y qué campo y qué opción corresponden a cada
// cosa de la tarea: el estado (columnas del campo Status), las fechas de inicio y de fin y la
// prioridad. Un campo a null no se sincroniza (el estado y la prioridad van entonces en labels).
// También sirve de formulario para elegirlos.
@Embeddable
public class TableroGitHub {

    @Column(name = "github_proyecto", length = 255)
    private String url;
    @Column(name = "github_proyecto_id", length = 100)
    private String proyectoId;
    @Column(name = "github_campo_estado_id", length = 100)
    private String campoEstado;
    @Column(name = "github_columna_todo", length = 100)
    private String columnaTodo;
    @Column(name = "github_columna_progreso", length = 100)
    private String columnaProgreso;
    @Column(name = "github_columna_hecha", length = 100)
    private String columnaHecha;
    @Column(name = "github_campo_inicio_id", length = 100)
    private String campoInicio;
    @Column(name = "github_campo_fin_id", length = 100)
    private String campoFin;
    @Column(name = "github_campo_prioridad_id", length = 100)
    private String campoPrioridad;
    @Column(name = "github_prioridad_alta", length = 100)
    private String prioridadAlta;
    @Column(name = "github_prioridad_media", length = 100)
    private String prioridadMedia;
    @Column(name = "github_prioridad_baja", length = 100)
    private String prioridadBaja;

    public TableroGitHub() {}

    public TableroGitHub copia() {
        TableroGitHub c = new TableroGitHub();
        c.url = url; c.proyectoId = proyectoId; c.campoEstado = campoEstado;
        c.columnaTodo = columnaTodo; c.columnaProgreso = columnaProgreso; c.columnaHecha = columnaHecha;
        c.campoInicio = campoInicio; c.campoFin = campoFin; c.campoPrioridad = campoPrioridad;
        c.prioridadAlta = prioridadAlta; c.prioridadMedia = prioridadMedia; c.prioridadBaja = prioridadBaja;
        return c;
    }

    // Los formularios mandan "" para «No sincronizar»
    private static String nulo(String valor) {
        return valor == null || valor.isBlank() ? null : valor;
    }

    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = nulo(url); }
    public String getProyectoId() { return proyectoId; }
    public void setProyectoId(String proyectoId) { this.proyectoId = nulo(proyectoId); }
    public String getCampoEstado() { return campoEstado; }
    public void setCampoEstado(String campoEstado) { this.campoEstado = nulo(campoEstado); }
    public String getColumnaTodo() { return columnaTodo; }
    public void setColumnaTodo(String columnaTodo) { this.columnaTodo = nulo(columnaTodo); }
    public String getColumnaProgreso() { return columnaProgreso; }
    public void setColumnaProgreso(String columnaProgreso) { this.columnaProgreso = nulo(columnaProgreso); }
    public String getColumnaHecha() { return columnaHecha; }
    public void setColumnaHecha(String columnaHecha) { this.columnaHecha = nulo(columnaHecha); }
    public String getCampoInicio() { return campoInicio; }
    public void setCampoInicio(String campoInicio) { this.campoInicio = nulo(campoInicio); }
    public String getCampoFin() { return campoFin; }
    public void setCampoFin(String campoFin) { this.campoFin = nulo(campoFin); }
    public String getCampoPrioridad() { return campoPrioridad; }
    public void setCampoPrioridad(String campoPrioridad) { this.campoPrioridad = nulo(campoPrioridad); }
    public String getPrioridadAlta() { return prioridadAlta; }
    public void setPrioridadAlta(String prioridadAlta) { this.prioridadAlta = nulo(prioridadAlta); }
    public String getPrioridadMedia() { return prioridadMedia; }
    public void setPrioridadMedia(String prioridadMedia) { this.prioridadMedia = nulo(prioridadMedia); }
    public String getPrioridadBaja() { return prioridadBaja; }
    public void setPrioridadBaja(String prioridadBaja) { this.prioridadBaja = nulo(prioridadBaja); }
}
