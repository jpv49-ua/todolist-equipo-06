package madstodolist.dto;

import madstodolist.model.ColorCategoriaEnum;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.model.PrioridadTareaEnum;

import org.springframework.format.annotation.DateTimeFormat;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

// Data Transfer Object para la clase Tarea
public class TareaData implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String titulo;
    private Long usuarioId;  // Esta es la ID del usuario asociado
    private String comentario;
    private Long equipoId;        // ID del equipo al que pertenece la tarea (null si es personal)
    private String equipoNombre;  // Nombre del equipo, para mostrarlo en las vistas
    private String usuarioNombre; // Nombre del usuario responsable
    private String usuarioEmail;  // Email del responsable (fallback si no tiene nombre)
    private EstadoTareaEnum estado;
    private Long categoriaId;        // ID de la categoría (null si no tiene)
    private String categoriaNombre;  // Nombre de la categoría, para mostrarlo en las vistas
    private ColorCategoriaEnum categoriaColor;  // Color de la categoría, para mostrarlo en las vistas
    private boolean destacada;       // Marcada con la estrella
    private PrioridadTareaEnum prioridad;
    // Fechas opcionales. Los formularios las envían en ISO (aaaa-mm-dd), el formato de <input type="date">
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fechaInicio;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fechaFin;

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

    public String getComentario() {
        return comentario;
    }

    public void setComentario(String comentario) {
        this.comentario = comentario;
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

    public Long getCategoriaId() {
        return categoriaId;
    }

    public void setCategoriaId(Long categoriaId) {
        this.categoriaId = categoriaId;
    }

    public String getCategoriaNombre() {
        return categoriaNombre;
    }

    public void setCategoriaNombre(String categoriaNombre) {
        this.categoriaNombre = categoriaNombre;
    }

    public ColorCategoriaEnum getCategoriaColor() {
        return categoriaColor;
    }

    public void setCategoriaColor(ColorCategoriaEnum categoriaColor) {
        this.categoriaColor = categoriaColor;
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
}
