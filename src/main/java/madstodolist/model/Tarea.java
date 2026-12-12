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
// Una issue de GitHub, como mucho en una tarea de cada equipo
@Table(name = "tareas", uniqueConstraints = @UniqueConstraint(name = "tareas_equipo_issue_unica",
        columnNames = {"equipo_id", "github_issue"}))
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

    // Prioridad de la tarea, guardada como texto. Es opcional (null = sin prioridad, como una
    // issue de GitHub sin ella); las tareas nuevas empiezan con MEDIA. El default de la columna
    // permite añadirla a una tabla con filas: las tareas que ya existían quedan con MEDIA.
    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(255) default 'MEDIA'")
    private PrioridadTareaEnum prioridad = PrioridadTareaEnum.MEDIA;

    // Fechas opcionales de inicio y de fin de la tarea (solo el día, sin hora)
    private LocalDate fechaInicio;
    private LocalDate fechaFin;

    // Cada cuánto se repite la tarea, guardado como texto (null: no se repite). Al completarla,
    // la recurrencia pasa a la siguiente repetición y esta deja de ser recurrente.
    @Enumerated(EnumType.STRING)
    private RecurrenciaTareaEnum recurrencia;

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

    // Cuándo pasó a Hecha (null si no está hecha). Lo calculan alCrear y alCambiar a partir de
    // actualizadaEn, así que en un cambio que viene de GitHub es la fecha de GitHub. No se envía a GitHub.
    @Column(name = "completada_en")
    private LocalDateTime completadaEn;

    // Sincronización con GitHub (solo tareas de un equipo conectado a un repositorio):
    // - githubIssue: número de su issue (null: solo está en la app).
    // - githubActualizadaEn: el updated_at de la issue la última vez que se leyó o se cambió.
    // - githubHuella: resumen de los campos que se sincronizan tal como están en GitHub; si
    //   la tarea ya no coincide, tiene cambios sin enviar.
    // - githubPendiente: hay que crear su issue o no se pudo enviar el último cambio; se
    //   reintenta con el token de githubPendienteUsuario (quien la cambió).
    @Column(name = "github_issue")
    private Integer githubIssue;
    @Column(name = "github_actualizada_en")
    private LocalDateTime githubActualizadaEn;
    @Column(name = "github_huella", length = 64)
    private String githubHuella;
    @Column(name = "github_pendiente", nullable = false, columnDefinition = "boolean not null default false")
    private boolean githubPendiente = false;
    @ManyToOne
    @JoinColumn(name = "github_pendiente_usuario_id")
    private Usuario githubPendienteUsuario;
    // Su tarjeta en el tablero de GitHub Projects del equipo y su updatedAt la última vez que se vio
    @Column(name = "github_item_id", length = 100)
    private String githubItemId;
    @Column(name = "github_tablero_actualizada_en")
    private LocalDateTime githubTableroActualizadaEn;
    // Assignees de su issue que no son miembros del equipo (sus usuarios de GitHub, separados por
    // comas): son responsables de la tarea, pero solo en GitHub
    @Column(name = "github_ajenos", length = 500)
    private String githubAjenos;

    public java.util.List<String> getGithubAjenos() {
        if (githubAjenos == null || githubAjenos.isBlank()) {
            return new java.util.ArrayList<>();
        }
        return new java.util.ArrayList<>(java.util.Arrays.asList(githubAjenos.split(",")));
    }

    public void setGithubAjenos(java.util.Collection<String> logins) {
        java.util.List<String> limpios = new java.util.ArrayList<>();
        if (logins != null) {
            for (String login : logins) {
                if (login != null && !login.isBlank() && limpios.stream().noneMatch(l -> l.equalsIgnoreCase(login.trim()))) {
                    limpios.add(login.trim());
                }
            }
        }
        limpios.sort(String.CASE_INSENSITIVE_ORDER);
        this.githubAjenos = limpios.isEmpty() ? null : String.join(",", limpios);
    }

    // Pull request mergeada que cerró su issue (y la dejó hecha)
    @Column(name = "github_cerrada_por_pr")
    private Integer githubCerradaPorPr;

    public Integer getGithubCerradaPorPr() { return githubCerradaPorPr; }

    public void setGithubCerradaPorPr(Integer githubCerradaPorPr) { this.githubCerradaPorPr = githubCerradaPorPr; }

    // Al aplicar un cambio de GitHub se guarda su fecha en actualizadaEn, en lugar de la de ahora
    @Transient
    private boolean cambioDeGitHub = false;

    // Si completadaEn se ha calculado en esta operación (no venía ya de la base de datos)
    @Transient
    private boolean completadaAhora = false;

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

    public RecurrenciaTareaEnum getRecurrencia() { return recurrencia; }

    public void setRecurrencia(RecurrenciaTareaEnum recurrencia) { this.recurrencia = recurrencia; }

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
        if (!cambioDeGitHub || actualizadaEn == null) {
            actualizadaEn = ahora;
        }
        calculaCompletadaEn();
    }

    @PreUpdate
    void alCambiar() {
        if (!cambioDeGitHub) {
            actualizadaEn = LocalDateTime.now();
        }
        calculaCompletadaEn();
    }

    // Hecha: se completó en el cambio que la dejó así (si ya lo estaba, no cambia). Si no: null
    private void calculaCompletadaEn() {
        if (estado != EstadoTareaEnum.DONE) {
            completadaEn = null;
        } else if (completadaEn == null) {
            completadaEn = actualizadaEn;
            completadaAhora = true;
        }
    }

    public LocalDateTime getCompletadaEn() { return completadaEn; }

    // Solo para conservar la fecha de una tarea recuperada (deshacer un borrado)
    public void setCompletadaEn(LocalDateTime completadaEn) { this.completadaEn = completadaEn; }

    // Cambio que viene de GitHub, hecho allí en esa fecha
    // Si la tarea se ha completado en esta misma operación, se completó en GitHub en esa fecha:
    // Hibernate puede haberla guardado antes (al hacer una consulta) con la hora de ahora.
    public void cambioDeGitHub(LocalDateTime cuando) {
        cambioDeGitHub = true;
        actualizadaEn = cuando;
        if (completadaAhora) {
            completadaEn = cuando;
        }
    }

    public String getGithubItemId() { return githubItemId; }

    public void setGithubItemId(String githubItemId) { this.githubItemId = githubItemId; }

    public LocalDateTime getGithubTableroActualizadaEn() { return githubTableroActualizadaEn; }

    public void setGithubTableroActualizadaEn(LocalDateTime githubTableroActualizadaEn) { this.githubTableroActualizadaEn = githubTableroActualizadaEn; }

    public Integer getGithubIssue() { return githubIssue; }

    public void setGithubIssue(Integer githubIssue) { this.githubIssue = githubIssue; }

    public LocalDateTime getGithubActualizadaEn() { return githubActualizadaEn; }

    public void setGithubActualizadaEn(LocalDateTime githubActualizadaEn) { this.githubActualizadaEn = githubActualizadaEn; }

    public String getGithubHuella() { return githubHuella; }

    public void setGithubHuella(String githubHuella) { this.githubHuella = githubHuella; }

    public boolean isGithubPendiente() { return githubPendiente; }

    public void setGithubPendiente(boolean githubPendiente) { this.githubPendiente = githubPendiente; }

    public Usuario getGithubPendienteUsuario() { return githubPendienteUsuario; }

    public void setGithubPendienteUsuario(Usuario githubPendienteUsuario) { this.githubPendienteUsuario = githubPendienteUsuario; }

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
