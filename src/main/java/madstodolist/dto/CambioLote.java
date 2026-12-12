package madstodolist.dto;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

// Lo necesario para deshacer una acción sobre varias tareas (TareaService.aplicaLote), o el borrado
// de una o varias (accion «borrar»): la acción, su valor (la prioridad o la categoría), una copia de
// cada tarea tal como estaba antes y las repeticiones que se crearon al completar tareas recurrentes.
// Se guarda en la sesión (PapeleraTareas) para el botón Deshacer y Ctrl+Z.
public class CambioLote implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String accion;
    private final String valor;
    private final List<TareaData> antes;
    private final List<Long> creadas;

    public CambioLote(String accion, String valor, List<TareaData> antes, List<Long> creadas) {
        this.accion = accion;
        this.valor = valor;
        this.antes = new ArrayList<>(antes);
        this.creadas = new ArrayList<>(creadas);
    }

    public static CambioLote borrado(List<TareaData> borradas) {
        return new CambioLote("borrar", null, borradas, List.of());
    }

    public String getAccion() { return accion; }
    public String getValor() { return valor; }
    public List<TareaData> getAntes() { return antes; }
    public List<Long> getCreadas() { return creadas; }

    public boolean isBorrado() {
        return "borrar".equals(accion);
    }
}
