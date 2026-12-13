package madstodolist.dto;

import org.springframework.format.annotation.DateTimeFormat;

import java.io.Serializable;
import java.time.LocalDate;

// Datos de un hito del equipo, con su progreso: cuántas de sus tareas están hechas
// (las descartadas no cuentan) y si va con retraso (abierto y con la fecha límite pasada)
public class HitoData implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String nombre;
    private String descripcion;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fechaLimite;
    private boolean cerrado;
    private Long equipoId;
    private Integer githubMilestone;
    private int numTareas;
    private int numHechas;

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

    public Long getEquipoId() { return equipoId; }
    public void setEquipoId(Long equipoId) { this.equipoId = equipoId; }

    public Integer getGithubMilestone() { return githubMilestone; }
    public void setGithubMilestone(Integer githubMilestone) { this.githubMilestone = githubMilestone; }

    public int getNumTareas() { return numTareas; }
    public void setNumTareas(int numTareas) { this.numTareas = numTareas; }

    public int getNumHechas() { return numHechas; }
    public void setNumHechas(int numHechas) { this.numHechas = numHechas; }

    // Porcentaje de tareas hechas, de 0 a 100 (0 si no tiene tareas)
    public int getPorcentaje() {
        return numTareas == 0 ? 0 : Math.round(100f * numHechas / numTareas);
    }

    // Abierto, con fecha límite pasada y con tareas sin hacer (o sin ninguna)
    public boolean isRetrasado() {
        return !cerrado && fechaLimite != null && fechaLimite.isBefore(LocalDate.now())
                && (numTareas == 0 || numHechas < numTareas);
    }
}
