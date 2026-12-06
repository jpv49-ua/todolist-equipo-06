package madstodolist.authentication;

import madstodolist.dto.TareaData;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.servlet.http.HttpSession;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

// Guarda en la sesión HTTP una copia de las últimas tareas borradas, para poder
// deshacer el borrado (botón Deshacer o Ctrl+Z / ⌘+Z). Es una pila: se recupera
// primero la última borrada. Cada pantalla solo recupera las suyas: el listado
// personal, las tareas personales del usuario; el detalle de un equipo, las de ese equipo.
// Al cerrar la sesión se pierde.
@Component
public class PapeleraTareas {

    static final int MAXIMO = 20;
    private static final String ATRIBUTO = "tareasBorradas";

    @Autowired
    HttpSession session;

    public void guarda(TareaData tarea) {
        Deque<TareaData> pila = pila();
        pila.push(tarea);
        while (pila.size() > MAXIMO) {
            pila.removeLast();
        }
        // Se vuelve a poner para que la sesión registre el cambio
        session.setAttribute(ATRIBUTO, pila);
    }

    public boolean hayPersonal(Long idUsuario) {
        return pila().stream().anyMatch(esPersonalDe(idUsuario));
    }

    public boolean hayDeEquipo(Long idEquipo) {
        return pila().stream().anyMatch(esDeEquipo(idEquipo));
    }

    public Optional<TareaData> sacaUltimaPersonal(Long idUsuario) {
        return saca(esPersonalDe(idUsuario));
    }

    public Optional<TareaData> sacaUltimaDeEquipo(Long idEquipo) {
        return saca(esDeEquipo(idEquipo));
    }

    private static Predicate<TareaData> esPersonalDe(Long idUsuario) {
        return t -> t.getEquipoId() == null && Objects.equals(t.getUsuarioId(), idUsuario);
    }

    private static Predicate<TareaData> esDeEquipo(Long idEquipo) {
        return t -> Objects.equals(t.getEquipoId(), idEquipo);
    }

    private Optional<TareaData> saca(Predicate<TareaData> condicion) {
        Deque<TareaData> pila = pila();
        Iterator<TareaData> it = pila.iterator();
        while (it.hasNext()) {
            TareaData tarea = it.next();
            if (condicion.test(tarea)) {
                it.remove();
                session.setAttribute(ATRIBUTO, pila);
                return Optional.of(tarea);
            }
        }
        return Optional.empty();
    }

    @SuppressWarnings("unchecked")
    private Deque<TareaData> pila() {
        Object pila = session.getAttribute(ATRIBUTO);
        return pila instanceof Deque ? (Deque<TareaData>) pila : new ArrayDeque<>();
    }
}
