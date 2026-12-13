package madstodolist.model;

import javax.persistence.*;
import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.Objects;

@Entity
@Table(name = "solicitudes_equipo")
public class SolicitudEquipo implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "equipo_id")
    private Equipo equipo;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    // Estado de la solicitud, guardado como texto en la BD
    @Enumerated(EnumType.STRING)
    private EstadoSolicitudEnum estado = EstadoSolicitudEnum.PENDIENTE;

    public SolicitudEquipo() { }

    public SolicitudEquipo(Equipo equipo, Usuario usuario) {
        this.equipo = equipo;
        this.usuario = usuario;
    }

    public Long getId() { return id; }

    public void setId(Long id) { this.id = id; }

    public Equipo getEquipo() { return equipo; }

    public void setEquipo(Equipo equipo) { this.equipo = equipo; }

    public Usuario getUsuario() { return usuario; }

    public void setUsuario(Usuario usuario) { this.usuario = usuario; }

    public EstadoSolicitudEnum getEstado() { return estado; }

    public void setEstado(EstadoSolicitudEnum estado) { this.estado = estado; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        SolicitudEquipo that = (SolicitudEquipo) o;
        if (id != null && that.id != null)
            return Objects.equals(id, that.id);
        return Objects.equals(equipo, that.equipo) && Objects.equals(usuario, that.usuario);
    }

    @Override
    public int hashCode() {
        return Objects.hash(equipo, usuario);
    }
}