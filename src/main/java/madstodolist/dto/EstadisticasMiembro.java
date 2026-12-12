package madstodolist.dto;

// Una fila de las estadísticas de un equipo: un miembro y sus tareas (una tarea compartida
// cuenta en cada uno de sus responsables)
public class EstadisticasMiembro {

    private final UsuarioData usuario;
    private final boolean tu;
    private final EstadisticasTareas estadisticas;

    public EstadisticasMiembro(UsuarioData usuario, boolean tu, EstadisticasTareas estadisticas) {
        this.usuario = usuario;
        this.tu = tu;
        this.estadisticas = estadisticas;
    }

    public UsuarioData getUsuario() {
        return usuario;
    }

    // Si es el usuario logeado
    public boolean isTu() {
        return tu;
    }

    public EstadisticasTareas getEstadisticas() {
        return estadisticas;
    }
}
