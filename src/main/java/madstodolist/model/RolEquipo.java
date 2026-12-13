package madstodolist.model;

import javax.persistence.*;
import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

//Rol que el líder de un equipo define para repartir entre sus miembros.
@Entity
@Table(name = "roles_equipo")
public class RolEquipo implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    private String nombre;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "equipo_id")
    private Equipo equipo;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "rol_usuario",
            joinColumns = {@JoinColumn(name = "fk_rol")},
            inverseJoinColumns = {@JoinColumn(name = "fk_usuario")})
    private Set<Usuario> usuarios = new HashSet<>();

    public RolEquipo() { }

    public RolEquipo(Equipo equipo, String nombre) {
        this.equipo = equipo;
        this.nombre = nombre;
    }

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

    public Equipo getEquipo() {
        return equipo;
    }

    public void setEquipo(Equipo equipo) {
        this.equipo = equipo;
    }

    public Set<Usuario> getUsuarios() {
        return usuarios;
    }

    public void setUsuarios(Set<Usuario> usuarios) {
        this.usuarios = usuarios;
    }

    public void addUsuario(Usuario usuario) {
        usuarios.add(usuario);
    }

    public void removeUsuario(Usuario usuario) {
        usuarios.remove(usuario);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RolEquipo rol = (RolEquipo) o;
        if (id != null && rol.id != null) {
            return Objects.equals(id, rol.id);
        }
        return Objects.equals(nombre, rol.nombre) && Objects.equals(equipo, rol.equipo);
    }

    @Override
    public int hashCode() {
        return Objects.hash(nombre, equipo);
    }
}