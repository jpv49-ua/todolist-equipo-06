package madstodolist.dto;

import java.util.List;

// Estadísticas de las tareas de un equipo: el total (cada tarea una vez), una fila por miembro
// y las tareas sin asignar. Una tarea compartida cuenta en cada responsable, así que la suma
// de los miembros puede ser mayor que el total. Una tarea cuyos responsables son solo assignees
// de GitHub que no son del equipo cuenta en el total, pero no en ningún miembro ni en «Sin asignar».
public class EstadisticasEquipo {

    private final EstadisticasTareas global;
    private final List<EstadisticasMiembro> miembros;
    private final EstadisticasTareas sinAsignar;

    public EstadisticasEquipo(EstadisticasTareas global, List<EstadisticasMiembro> miembros,
                              EstadisticasTareas sinAsignar) {
        this.global = global;
        this.miembros = miembros;
        this.sinAsignar = sinAsignar;
    }

    public EstadisticasTareas getGlobal() {
        return global;
    }

    public List<EstadisticasMiembro> getMiembros() {
        return miembros;
    }

    public EstadisticasTareas getSinAsignar() {
        return sinAsignar;
    }
}
