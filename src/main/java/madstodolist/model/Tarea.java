package madstodolist.model;

import javax.persistence.*;
import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

@Entity
@Table(name = "tareas")
public class Tarea implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @NotNull
    private String titulo;

    // Relación muchos-a-uno entre tareas y usuario
    @ManyToOne
    // Nombre de la columna en la BD que guarda físicamente
    // el ID del usuario con el que está asociado una tarea
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    //Equipo al que pertenece la tarea. (tarea sin equipo)
    @ManyToOne
    @JoinColumn(name = "equipo_id")
    private Equipo equipo;

    // Descripción opcional de la tarea, en Markdown y sin límite de longitud, como el
    // cuerpo de una issue de GitHub. Hasta la 1.3.0 era el «comentario» de la tarea.
    @Column(columnDefinition = "text")
    private String descripcion;

    // Estado de la tarea, guardado como texto en la BD
    @Enumerated(EnumType.STRING)
    private EstadoTareaEnum estado = EstadoTareaEnum.TODO;

    // Responsables de una tarea de equipo (pueden ser varios, como los assignees de una issue
    // de GitHub; sin ninguno, la tarea está sin asignar). Las tareas personales no tienen:
    // son de su usuario.
    @ManyToMany
    @JoinTable(name = "tarea_responsable",
            joinColumns = @JoinColumn(name = "fk_tarea"),
            inverseJoinColumns = @JoinColumn(name = "fk_usuario"))
    private Set<Usuario> responsables = new HashSet<>();

    // Orden de la tarea de equipo en el tablero, el reparto y el detalle del equipo (las de
    // menor posición, primero). Las tareas personales no tienen.
    private Integer posicion;

    // Hito del equipo en el que está la tarea (solo tareas de equipo; como máximo uno)
    @ManyToOne
    @JoinColumn(name = "hito_id")
    private Hito hito;

    // Categorías de la tarea (del mismo usuario o equipo que la tarea). Puede tener varias,
    // como una issue de GitHub tiene varias labels.
    @ManyToMany
    @JoinTable(name = "tarea_categoria",
            joinColumns = @JoinColumn(name = "fk_tarea"),
            inverseJoinColumns = @JoinColumn(name = "fk_categoria"))
    private Set<Categoria> categorias = new HashSet<>();

    // Tarea destacada con una estrella (tipo Gmail). El default de la columna permite
    // añadirla a una tabla con filas; en un equipo la ven igual todos los miembros.
    @Column(nullable = false, columnDefinition = "boolean not null default false")
    private boolean destacada = false;

    // Prioridad de la tarea, guardada como texto. El default de la columna permite
    // añadirla a una tabla con filas: las tareas que ya existían quedan con MEDIA.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(255) not null default 'MEDIA'")
    private PrioridadTareaEnum prioridad = PrioridadTareaEnum.MEDIA;

    // Fechas opcionales de inicio y de fin de la tarea (solo el día, sin hora)
    private LocalDate fechaInicio;
    private LocalDate fechaFin;

    // Quién creó la tarea (opcional: las tareas anteriores a la 1.4.0 no lo saben, y las que
    // vienen de una issue de GitHub cuyo autor no tiene cuenta en la app solo guardan su
    // usuario de GitHub en githubAutor)
    @ManyToOne
    @JoinColumn(name = "creada_por_id")
    private Usuario creadaPor;

    @Column(name = "github_autor", length = 39)
    private String githubAutor;

    // Cuándo se creó y cuándo se cambió por última vez. Se rellenan solas al guardar
    // (alCrear y alCambiar). El default de las columnas permite añadirlas a una tabla con filas.
    @Column(name = "creada_en", nullable = false, columnDefinition = "timestamp not null default current_timestamp")
    private LocalDateTime creadaEn;

    @Column(name = "actualizada_en", nullable = false, columnDefinition = "timestamp not null default current_timestamp")
    private LocalDateTime actualizadaEn;

    // Constructor vacío necesario para JPA/Hibernate.
    // No debe usarse desde la aplicación.
    public Tarea() {}

    // Al crear una tarea la asociamos automáticamente a un usuario
    public Tarea(Usuario usuario, String titulo) {
        this.titulo = titulo;
        setUsuario(usuario); // Esto añadirá la tarea a la lista de tareas del usuario
    }

    // Tarea de equipo sin responsable asignado
    public Tarea(Equipo equipo, String titulo) {
        this.titulo = titulo;
        this.equipo = equipo;
    }

    // Getters y setters básicos

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitulo() {
        return titulo;
    }

    public void setTitulo(String titulo) {
        this.titulo = titulo;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public Equipo getEquipo() {
        return equipo;
    }

    public void setEquipo(Equipo equipo) {
        this.equipo = equipo;
    }

    public EstadoTareaEnum getEstado() { return estado; }

    public void setEstado(EstadoTareaEnum estado) { this.estado = estado; }

    public Set<Categoria> getCategorias() { return categorias; }

    public Set<Usuario> getResponsables() { return responsables; }

    public Integer getPosicion() { return posicion; }

    public void setPosicion(Integer posicion) { this.posicion = posicion; }

    public Hito getHito() { return hito; }

    public void setHito(Hito hito) { this.hito = hito; }

    public boolean isDestacada() { return destacada; }

    public void setDestacada(boolean destacada) { this.destacada = destacada; }

    public PrioridadTareaEnum getPrioridad() { return prioridad; }

    public void setPrioridad(PrioridadTareaEnum prioridad) { this.prioridad = prioridad; }

    public LocalDate getFechaInicio() { return fechaInicio; }

    public void setFechaInicio(LocalDate fechaInicio) { this.fechaInicio = fechaInicio; }

    public LocalDate getFechaFin() { return fechaFin; }

    public void setFechaFin(LocalDate fechaFin) { this.fechaFin = fechaFin; }

    public Usuario getCreadaPor() { return creadaPor; }

    public void setCreadaPor(Usuario creadaPor) { this.creadaPor = creadaPor; }

    public String getGithubAutor() { return githubAutor; }

    public void setGithubAutor(String githubAutor) { this.githubAutor = githubAutor; }

    public LocalDateTime getCreadaEn() { return creadaEn; }

    // Solo para conservar la fecha de una tarea recuperada o de una issue importada
    public void setCreadaEn(LocalDateTime creadaEn) { this.creadaEn = creadaEn; }

    public LocalDateTime getActualizadaEn() { return actualizadaEn; }

    @PrePersist
    void alCrear() {
        LocalDateTime ahora = LocalDateTime.now();
        if (creadaEn == null) {
            creadaEn = ahora;
        }
        actualizadaEn = ahora;
    }

    @PreUpdate
    void alCambiar() {
        actualizadaEn = LocalDateTime.now();
    }

    // Getters y setters de la relación muchos-a-uno con Usuario

    public Usuario getUsuario() {
        return usuario;
    }

    // Método para establecer la relación con el usuario

    public void setUsuario(Usuario usuario) {
        if (this.usuario != usuario) {
            // Hay que quitarla del usuario anterior, si lo tenía
            if (this.usuario != null) {
                this.usuario.getTareas().remove(this);
            }
            this.usuario = usuario;
            if (usuario != null) {
                usuario.addTarea(this);
            }
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Tarea tarea = (Tarea) o;
        if (id != null && tarea.id != null)
            // Si tenemos los ID, comparamos por ID
            return Objects.equals(id, tarea.id);
        // si no comparamos por campos obligatorios
        return Objects.equals(titulo, tarea.titulo) &&
                Objects.equals(usuario, tarea.usuario);
    }

    @Override
    public int hashCode() {
        return Objects.hash(titulo, usuario);
    }
}
