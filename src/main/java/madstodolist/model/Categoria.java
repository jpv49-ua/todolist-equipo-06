package madstodolist.model;

import javax.persistence.*;
import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.Objects;

// Categoría con la que se clasifican las tareas. Igual que una tarea,
// pertenece a un usuario (categoría personal) o a un equipo.
@Entity
@Table(name = "categorias")
public class Categoria implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    private String nombre;

    // Color con el que se muestra la categoría, guardado como texto en la BD
    @NotNull
    @Enumerated(EnumType.STRING)
    private ColorCategoriaEnum color = ColorCategoriaEnum.GRIS;

    // Label de GitHub de una categoría de un equipo conectado: su id y su nombre y su color (el
    // de la paleta más parecido) la última vez que se vio, para saber si han cambiado en GitHub
    @Column(name = "github_label_id", length = 100)
    private String githubLabelId;
    @Column(name = "github_label_nombre")
    private String githubLabelNombre;
    @Enumerated(EnumType.STRING)
    @Column(name = "github_label_color", length = 20)
    private ColorCategoriaEnum githubLabelColor;

    public String getGithubLabelId() { return githubLabelId; }

    public void setGithubLabelId(String githubLabelId) { this.githubLabelId = githubLabelId; }

    public String getGithubLabelNombre() { return githubLabelNombre; }

    public void setGithubLabelNombre(String githubLabelNombre) { this.githubLabelNombre = githubLabelNombre; }

    public ColorCategoriaEnum getGithubLabelColor() { return githubLabelColor; }

    public void setGithubLabelColor(ColorCategoriaEnum githubLabelColor) { this.githubLabelColor = githubLabelColor; }

    // Usuario propietario (null si es una categoría de equipo)
    @ManyToOne
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    // Equipo propietario (null si es una categoría personal)
    @ManyToOne
    @JoinColumn(name = "equipo_id")
    private Equipo equipo;

    // Constructor vacío necesario para JPA/Hibernate.
    public Categoria() {}

    public Categoria(Usuario usuario, String nombre) {
        this.usuario = usuario;
        this.nombre = nombre;
    }

    public Categoria(Equipo equipo, String nombre) {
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

    public ColorCategoriaEnum getColor() {
        return color;
    }

    public void setColor(ColorCategoriaEnum color) {
        this.color = color;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public void setUsuario(Usuario usuario) {
        this.usuario = usuario;
    }

    public Equipo getEquipo() {
        return equipo;
    }

    public void setEquipo(Equipo equipo) {
        this.equipo = equipo;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Categoria categoria = (Categoria) o;
        if (id != null && categoria.id != null)
            return Objects.equals(id, categoria.id);
        return Objects.equals(nombre, categoria.nombre) &&
                Objects.equals(usuario, categoria.usuario) &&
                Objects.equals(equipo, categoria.equipo);
    }

    @Override
    public int hashCode() {
        return Objects.hash(nombre);
    }
}
