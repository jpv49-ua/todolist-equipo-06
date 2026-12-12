package madstodolist.authentication;

import madstodolist.dto.TareaData;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.servlet.http.HttpSession;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

// Guarda en la sesión HTTP una copia de las últimas tareas borradas, para poder
// deshacer el borrado (botón Deshacer o Ctrl+Z / ⌘+Z). Es una pila de lotes: cada
// borrado apila las tareas que borró (una sola, o varias si se borraron en lote desde
// Mis tareas), y Deshacer recupera primero el último lote entero. Cada pantalla solo
// recupera las suyas: el listado personal, las tareas personales del usuario; el
// detalle de un equipo, las de ese equipo. Al cerrar la sesión se pierde.
@Component
public class PapeleraTareas {

    static final int MAXIMO = 20;
    private static final String ATRIBUTO = "tareasBorradas";

    @Autowired
    HttpSession session;

    public void guarda(TareaData tarea) {
        guardaLote(List.of(tarea));
    }

    // Todas las tareas del lote tienen que ser del mismo sitio (del mismo usuario o del mismo equipo)
    public void guardaLote(List<TareaData> tareas) {
        if (tareas.isEmpty()) {
            return;
        }
        Deque<List<TareaData>> pila = pila();
        pila.push(new ArrayList<>(tareas));
        while (pila.size() > MAXIMO) {
            pila.removeLast();
        }
        // Se vuelve a poner para que la sesión registre el cambio
        session.setAttribute(ATRIBUTO, pila);
    }

    public boolean hayPersonal(Long idUsuario) {
        return pila().stream().anyMatch(lote -> esPersonalDe(idUsuario).test(lote.get(0)));
    }

    public boolean hayDeEquipo(Long idEquipo) {
        return pila().stream().anyMatch(lote -> esDeEquipo(idEquipo).test(lote.get(0)));
    }

    // El último lote de tareas personales del usuario (vacío si no hay ninguno)
    public List<TareaData> sacaUltimoLotePersonal(Long idUsuario) {
        return saca(esPersonalDe(idUsuario));
    }

    // El último lote de tareas del equipo (vacío si no hay ninguno)
    public List<TareaData> sacaUltimoLoteDeEquipo(Long idEquipo) {
        return saca(esDeEquipo(idEquipo));
    }

    private static Predicate<TareaData> esPersonalDe(Long idUsuario) {
        return t -> t.getEquipoId() == null && Objects.equals(t.getUsuarioId(), idUsuario);
    }

    private static Predicate<TareaData> esDeEquipo(Long idEquipo) {
        return t -> Objects.equals(t.getEquipoId(), idEquipo);
    }

    private List<TareaData> saca(Predicate<TareaData> condicion) {
        Deque<List<TareaData>> pila = pila();
        Iterator<List<TareaData>> it = pila.iterator();
        while (it.hasNext()) {
            List<TareaData> lote = it.next();
            if (condicion.test(lote.get(0))) {
                it.remove();
                session.setAttribute(ATRIBUTO, pila);
                return lote;
            }
        }
        return List.of();
    }

    @SuppressWarnings("unchecked")
    private Deque<List<TareaData>> pila() {
        Object pila = session.getAttribute(ATRIBUTO);
        return pila instanceof Deque ? (Deque<List<TareaData>>) pila : new ArrayDeque<>();
    }
}
