package madstodolist.controller;

import madstodolist.dto.TareaData;

import javax.servlet.http.HttpSession;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

// Orden de las tareas en el listado personal y en el detalle del equipo. Se elige con el
// parámetro «orden» y se recuerda en la sesión, así que se conserva al volver al listado
// después de cambiar o borrar una tarea sin tener que pasarlo en cada redirección.
final class OrdenTareas {

    static final String RECIENTES = "recientes";
    static final String ATRIBUTO_SESION = "ordenTareas";

    private OrdenTareas() {}

    // Si se pide un orden, se guarda (vacío vuelve al orden por defecto); si no, el guardado
    static String elige(String pedido, HttpSession session) {
        if (pedido != null) {
            if (RECIENTES.equals(pedido)) {
                session.setAttribute(ATRIBUTO_SESION, RECIENTES);
            } else {
                session.removeAttribute(ATRIBUTO_SESION);
            }
        }
        return RECIENTES.equals(session.getAttribute(ATRIBUTO_SESION)) ? RECIENTES : "";
    }

    // «Más recientes»: de la creada más tarde a la más antigua. Si no, se dejan como vienen.
    static List<TareaData> aplica(List<TareaData> tareas, String orden) {
        if (!RECIENTES.equals(orden)) {
            return tareas;
        }
        List<TareaData> ordenadas = new ArrayList<>(tareas);
        ordenadas.sort(Comparator.comparing(TareaData::getCreadaEn,
                        Comparator.nullsLast(Comparator.<LocalDateTime>reverseOrder()))
                .thenComparing(TareaData::getId, Comparator.reverseOrder()));
        return ordenadas;
    }
}
