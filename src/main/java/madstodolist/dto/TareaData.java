package madstodolist.dto;

import madstodolist.model.EstadoTareaEnum;
import madstodolist.model.PrioridadTareaEnum;
import madstodolist.model.RecurrenciaTareaEnum;

import org.springframework.format.annotation.DateTimeFormat;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

// Data Transfer Object para la clase Tarea
public class TareaData implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String titulo;
    private Long usuarioId;  // Esta es la ID del usuario asociado
    private String descripcion;
    private Long equipoId;        // ID del equipo al que pertenece la tarea (null si es personal)
    private String equipoNombre;  // Nombre del equipo, para mostrarlo en las vistas
    private String usuarioNombre; // Nombre del usuario responsable
    private String usuarioEmail;  // Email del responsable (fallback si no tiene nombre)
    private EstadoTareaEnum estado;
    // Categorías de la tarea: sus ids (los formularios las envían así, una casilla por categoría)
    // y sus datos, ordenadas por nombre, para mostrarlas en las vistas. Las rellena ModelMapperConfig.
    private List<Long> categoriaIds = new ArrayList<>();
    private List<CategoriaData> categorias = new ArrayList<>();
    // Responsables de una tarea de equipo: sus ids (los formularios los envían así, una casilla
    // por miembro) y sus datos, ordenados por nombre. Los rellena ModelMapperConfig.
    private List<Long> responsableIds = new ArrayList<>();
    // Hito de una tarea de equipo (opcional)
    private Long hitoId;
    // Orden en el tablero (solo tareas de equipo)
    private Integer posicion;
    private String hitoNombre;
    private List<ResponsableData> responsables = new ArrayList<>();
    // Quién creó la tarea y cuándo, y cuándo se cambió por última vez
    private Long creadaPorId;
    private String creadaPorNombre;
    private String creadaPorEmail;
    private String githubAutor;
    private LocalDateTime creadaEn;
    private LocalDateTime actualizadaEn;
    // Cuándo pasó a Hecha (null si no está hecha)
    private LocalDateTime completadaEn;
    // Número de su issue de GitHub (null: solo está en la app) y si tiene cambios sin enviar
    private Integer githubIssue;
    private boolean githubPendiente;
    // Pull request mergeada que cerró su issue
    private Integer githubCerradaPorPr;

    public Integer getGithubCerradaPorPr() { return githubCerradaPorPr; }

    public void setGithubCerradaPorPr(Integer githubCerradaPorPr) { this.githubCerradaPorPr = githubCerradaPorPr; }  // Color de la categoría, para mostrarlo en las vistas
    private boolean destacada;       // Marcada con la estrella
    private PrioridadTareaEnum prioridad;
    // Fechas opcionales. Los formularios las envían en ISO (aaaa-mm-dd), el formato de <input type="date">
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fechaInicio;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fechaFin;
    private RecurrenciaTareaEnum recurrencia;  // Cada cuánto se repite (null: no se repite)

    // Getters y setters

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

    public Long getUsuarioId() {
        return usuarioId;
    }

    public void setUsuarioId(Long usuarioId) {
        this.usuarioId = usuarioId;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public Long getEquipoId() {
        return equipoId;
    }

    public void setEquipoId(Long equipoId) {
        this.equipoId = equipoId;
    }

    public String getEquipoNombre() {
        return equipoNombre;
    }

    public void setEquipoNombre(String equipoNombre) {
        this.equipoNombre = equipoNombre;
    }

    public String getUsuarioNombre() {
        return usuarioNombre;
    }

    public void setUsuarioNombre(String usuarioNombre) {
        this.usuarioNombre = usuarioNombre;
    }

    public String getUsuarioEmail() {
        return usuarioEmail;
    }

    public void setUsuarioEmail(String usuarioEmail) {
        this.usuarioEmail = usuarioEmail;
    }

    public EstadoTareaEnum getEstado() {
        return estado;
    }

    public void setEstado(EstadoTareaEnum estado) {
        this.estado = estado;
    }

    public List<Long> getCategoriaIds() {
        return categoriaIds;
    }

    public void setCategoriaIds(List<Long> categoriaIds) {
        this.categoriaIds = categoriaIds != null ? categoriaIds : new ArrayList<>();
    }

    public Integer getPosicion() {
        return posicion;
    }

    public void setPosicion(Integer posicion) {
        this.posicion = posicion;
    }

    public Long getHitoId() {
        return hitoId;
    }

    public void setHitoId(Long hitoId) {
        this.hitoId = hitoId;
    }

    public String getHitoNombre() {
        return hitoNombre;
    }

    public void setHitoNombre(String hitoNombre) {
        this.hitoNombre = hitoNombre;
    }

    public List<Long> getResponsableIds() {
        return responsableIds;
    }

    public void setResponsableIds(List<Long> responsableIds) {
        this.responsableIds = responsableIds != null ? responsableIds : new ArrayList<>();
    }

    public List<ResponsableData> getResponsables() {
        return responsables;
    }

    public void setResponsables(List<ResponsableData> responsables) {
        this.responsables = responsables != null ? responsables : new ArrayList<>();
    }

    // Los nombres de los demás responsables (sin el de ese id), para «con Ana García», con los
    // assignees de GitHub que no son del equipo como @usuario
    public String otrosResponsables(Long idResponsable) {
        return otros(idResponsable, null);
    }

    // Lo mismo, para la fila de un assignee de GitHub que no es del equipo
    public String otrosResponsablesDeGitHub(String login) {
        return otros(null, login);
    }

    private String otros(Long idResponsable, String login) {
        java.util.stream.Stream<String> miembros = responsables.stream()
                .filter(r -> !r.getId().equals(idResponsable)).map(ResponsableData::getNombre);
        java.util.stream.Stream<String> ajenos = githubAjenos.stream()
                .filter(l -> !l.equalsIgnoreCase(login)).map(l -> "@" + l);
        return java.util.stream.Stream.concat(miembros, ajenos).collect(java.util.stream.Collectors.joining(", "));
    }

    // Si la tarea de equipo no tiene ningún responsable, ni en el equipo ni solo en GitHub
    public boolean isSinAsignar() {
        return responsables.isEmpty() && githubAjenos.isEmpty();
    }

    // Assignees de su issue de GitHub que no son miembros del equipo (sus usuarios de GitHub)
    private List<String> githubAjenos = new ArrayList<>();

    public List<String> getGithubAjenos() { return githubAjenos; }

    public void setGithubAjenos(List<String> githubAjenos) {
        this.githubAjenos = githubAjenos != null ? new ArrayList<>(githubAjenos) : new ArrayList<>();
    }

    public List<CategoriaData> getCategorias() {
        return categorias;
    }

    public void setCategorias(List<CategoriaData> categorias) {
        this.categorias = categorias != null ? categorias : new ArrayList<>();
    }

    public boolean isDestacada() {
        return destacada;
    }

    public void setDestacada(boolean destacada) {
        this.destacada = destacada;
    }

    public PrioridadTareaEnum getPrioridad() {
        return prioridad;
    }

    public void setPrioridad(PrioridadTareaEnum prioridad) {
        this.prioridad = prioridad;
    }

    public LocalDate getFechaInicio() {
        return fechaInicio;
    }

    public void setFechaInicio(LocalDate fechaInicio) {
        this.fechaInicio = fechaInicio;
    }

    public LocalDate getFechaFin() {
        return fechaFin;
    }

    public void setFechaFin(LocalDate fechaFin) {
        this.fechaFin = fechaFin;
    }

    // Vencida: su fecha de fin ya pasó y no está hecha ni descartada (como HitoData.isRetrasado)
    public boolean isVencida() {
        return sinTerminar() && fechaFin != null && fechaFin.isBefore(LocalDate.now());
    }

    // Vence hoy: su fecha de fin es hoy y no está hecha ni descartada
    public boolean isVenceHoy() {
        return sinTerminar() && fechaFin != null && fechaFin.isEqual(LocalDate.now());
    }

    private boolean sinTerminar() {
        return estado != EstadoTareaEnum.DONE && estado != EstadoTareaEnum.DESCARTADA;
    }

    public RecurrenciaTareaEnum getRecurrencia() {
        return recurrencia;
    }

    public void setRecurrencia(RecurrenciaTareaEnum recurrencia) {
        this.recurrencia = recurrencia;
    }

    public Long getCreadaPorId() { return creadaPorId; }

    public void setCreadaPorId(Long creadaPorId) { this.creadaPorId = creadaPorId; }

    public String getCreadaPorNombre() { return creadaPorNombre; }

    public void setCreadaPorNombre(String creadaPorNombre) { this.creadaPorNombre = creadaPorNombre; }

    public String getCreadaPorEmail() { return creadaPorEmail; }

    public void setCreadaPorEmail(String creadaPorEmail) { this.creadaPorEmail = creadaPorEmail; }

    public String getGithubAutor() { return githubAutor; }

    public void setGithubAutor(String githubAutor) { this.githubAutor = githubAutor; }

    public LocalDateTime getCreadaEn() { return creadaEn; }

    public void setCreadaEn(LocalDateTime creadaEn) { this.creadaEn = creadaEn; }

    public LocalDateTime getActualizadaEn() { return actualizadaEn; }

    public void setActualizadaEn(LocalDateTime actualizadaEn) { this.actualizadaEn = actualizadaEn; }

    public LocalDateTime getCompletadaEn() { return completadaEn; }

    public void setCompletadaEn(LocalDateTime completadaEn) { this.completadaEn = completadaEn; }

    // En el calendario una tarea ocupa del inicio al fin; si solo tiene una fecha, ocupa ese
    // día, y sin fechas no ocupa ninguno. Dice si ocupa algún día entre desde y hasta.
    public boolean seSolapaCon(LocalDate desde, LocalDate hasta) {
        LocalDate inicio = fechaInicio != null ? fechaInicio : fechaFin;
        LocalDate fin = fechaFin != null ? fechaFin : fechaInicio;
        return inicio != null && !fin.isBefore(desde) && !inicio.isAfter(hasta);
    }

    // Sobreescribimos equals y hashCode para que dos tareas sean iguales
    // si tienen el mismo ID (ignoramos el resto de atributos)

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TareaData)) return false;
        TareaData tareaData = (TareaData) o;
        return Objects.equals(id, tareaData.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    public Integer getGithubIssue() { return githubIssue; }

    public void setGithubIssue(Integer githubIssue) { this.githubIssue = githubIssue; }

    public boolean isGithubPendiente() { return githubPendiente; }

    public void setGithubPendiente(boolean githubPendiente) { this.githubPendiente = githubPendiente; }
}
