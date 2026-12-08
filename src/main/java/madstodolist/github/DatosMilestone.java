package madstodolist.github;

import java.time.LocalDate;

// Lo que se envía a GitHub al crear o cambiar un milestone (todo; la fecha null la quita)
public class DatosMilestone {

    private final String titulo;
    private final String descripcion;
    private final LocalDate fechaLimite;
    private final boolean abierto;

    public DatosMilestone(String titulo, String descripcion, LocalDate fechaLimite, boolean abierto) {
        this.titulo = titulo;
        this.descripcion = descripcion;
        this.fechaLimite = fechaLimite;
        this.abierto = abierto;
    }

    public String getTitulo() { return titulo; }

    public String getDescripcion() { return descripcion; }

    public LocalDate getFechaLimite() { return fechaLimite; }

    public boolean isAbierto() { return abierto; }
}
