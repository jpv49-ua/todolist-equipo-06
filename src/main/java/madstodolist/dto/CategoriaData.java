package madstodolist.dto;

import madstodolist.model.ColorCategoriaEnum;

import java.io.Serializable;
import java.util.Objects;

// Data Transfer Object para la clase Categoria
public class CategoriaData implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String nombre;
    private Long usuarioId;  // Usuario propietario (null si es de equipo)
    private Long equipoId;   // Equipo propietario (null si es personal)
    private ColorCategoriaEnum color;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public void setUsuarioId(Long usuarioId) {
        this.usuarioId = usuarioId;
    }

    public Long getEquipoId() {
        return equipoId;
    }

    public void setEquipoId(Long equipoId) {
        this.equipoId = equipoId;
    }

    public ColorCategoriaEnum getColor() {
        return color;
    }

    public void setColor(ColorCategoriaEnum color) {
        this.color = color;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CategoriaData)) return false;
        CategoriaData that = (CategoriaData) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    // Es la label de un repositorio de GitHub (de un equipo conectado)
    private boolean enGitHub;

    public boolean isEnGitHub() { return enGitHub; }

    public void setEnGitHub(boolean enGitHub) { this.enGitHub = enGitHub; }
}
