package madstodolist.dto;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class RolEquipoData {

    private Long id;
    private String nombre;
    private Long equipoId;
    private List<UsuarioData> miembros = new ArrayList<>();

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

    public Long getEquipoId() {
        return equipoId;
    }

    public void setEquipoId(Long equipoId) {
        this.equipoId = equipoId;
    }

    public List<UsuarioData> getMiembros() {
        return miembros;
    }

    public void setMiembros(List<UsuarioData> miembros) {
        this.miembros = miembros;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RolEquipoData that = (RolEquipoData) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}