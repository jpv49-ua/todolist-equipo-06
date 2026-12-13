package madstodolist.github;

import java.time.LocalDate;
import java.time.LocalDateTime;

// Milestone de un repositorio de GitHub. Los métodos sin get lo rellenan y devuelven el mismo.
public class MilestoneGitHub {

    private final int numero;
    private final String titulo;
    private String descripcion;
    private LocalDate fechaLimite;
    private boolean abierto = true;
    private LocalDateTime actualizadoEn;

    public MilestoneGitHub(int numero, String titulo) {
        this.numero = numero;
        this.titulo = titulo;
    }

    public MilestoneGitHub descripcion(String descripcion) { this.descripcion = descripcion; return this; }

    public MilestoneGitHub fechaLimite(LocalDate fechaLimite) { this.fechaLimite = fechaLimite; return this; }

    public MilestoneGitHub cerrado() { this.abierto = false; return this; }

    public MilestoneGitHub actualizado(LocalDateTime actualizadoEn) { this.actualizadoEn = actualizadoEn; return this; }

    public int getNumero() { return numero; }

    public String getTitulo() { return titulo; }

    public String getDescripcion() { return descripcion; }

    public LocalDate getFechaLimite() { return fechaLimite; }

    public boolean isAbierto() { return abierto; }

    public LocalDateTime getActualizadoEn() { return actualizadoEn; }
}
