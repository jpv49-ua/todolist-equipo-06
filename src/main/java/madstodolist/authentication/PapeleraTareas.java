package madstodolist.authentication;

import madstodolist.dto.CambioLote;
import madstodolist.dto.TareaData;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.servlet.http.HttpSession;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

// Guarda en la sesión HTTP una copia de las últimas tareas borradas, para poder
// deshacer el borrado (botón Deshacer o Ctrl+Z / ⌘+Z), y de las cambiadas con una acción
// en lote de Mis tareas, para deshacer el cambio igual (ver CambioLote). Es una pila de lotes: cada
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
        guardaCambio(CambioLote.borrado(tareas));
    }

    // Una acción en lote de Mis tareas (destacar, prioridad…), para poder deshacerla igual que un borrado
    public void guardaCambio(CambioLote cambio) {
        if (cambio.getAntes().isEmpty()) {
            return;
        }
        Deque<CambioLote> pila = pila();
        pila.push(cambio);
        while (pila.size() > MAXIMO) {
            pila.removeLast();
        }
        // Se vuelve a poner para que la sesión registre el cambio
        session.setAttribute(ATRIBUTO, pila);
    }

    // Si hay algo que deshacer en Mis tareas del usuario (un borrado o un cambio en lote)
    public boolean hayPersonal(Long idUsuario) {
        return pila().stream().anyMatch(lote -> esPersonalDe(idUsuario).test(lote.getAntes().get(0)));
    }

    public boolean hayDeEquipo(Long idEquipo) {
        return pila().stream().anyMatch(lote -> esDeEquipo(idEquipo).test(lote.getAntes().get(0)));
    }

    // Lo último que se hizo en Mis tareas del usuario (null si no hay nada)
    public CambioLote sacaUltimoLotePersonal(Long idUsuario) {
        return saca(esPersonalDe(idUsuario));
    }

    // El último lote de tareas del equipo borradas (vacío si no hay ninguno)
    public List<TareaData> sacaUltimoLoteDeEquipo(Long idEquipo) {
        CambioLote lote = saca(esDeEquipo(idEquipo));
        return lote == null ? List.of() : lote.getAntes();
    }

    private static Predicate<TareaData> esPersonalDe(Long idUsuario) {
        return t -> t.getEquipoId() == null && Objects.equals(t.getUsuarioId(), idUsuario);
    }

    private static Predicate<TareaData> esDeEquipo(Long idEquipo) {
        return t -> Objects.equals(t.getEquipoId(), idEquipo);
    }

    private CambioLote saca(Predicate<TareaData> condicion) {
        Deque<CambioLote> pila = pila();
        Iterator<CambioLote> it = pila.iterator();
        while (it.hasNext()) {
            CambioLote lote = it.next();
            if (condicion.test(lote.getAntes().get(0))) {
                it.remove();
                session.setAttribute(ATRIBUTO, pila);
                return lote;
            }
        }
        return null;
    }

    // De una sesión anterior a este formato (listas de tareas borradas) se empieza de cero
    @SuppressWarnings("unchecked")
    private Deque<CambioLote> pila() {
        Object pila = session.getAttribute(ATRIBUTO);
        if (pila instanceof Deque && ((Deque<?>) pila).stream().allMatch(e -> e instanceof CambioLote)) {
            return (Deque<CambioLote>) pila;
        }
        return new ArrayDeque<>();
    }
}
