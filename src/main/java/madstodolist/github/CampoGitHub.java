package madstodolist.github;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

// Campo de un tablero de GitHub Projects que la app sabe usar: de selección (como Status o
// Priority, con sus opciones: nombre → id) o de fecha
public class CampoGitHub {

    private final String id;
    private final String nombre;
    private final boolean seleccion;
    private final Map<String, String> opciones;

    private CampoGitHub(String id, String nombre, boolean seleccion, Map<String, String> opciones) {
        this.id = id;
        this.nombre = nombre;
        this.seleccion = seleccion;
        this.opciones = Collections.unmodifiableMap(new LinkedHashMap<>(opciones));
    }

    public static CampoGitHub seleccion(String id, String nombre, Map<String, String> opciones) {
        return new CampoGitHub(id, nombre, true, opciones);
    }

    public static CampoGitHub fecha(String id, String nombre) {
        return new CampoGitHub(id, nombre, false, Map.of());
    }

    public String getId() { return id; }

    public String getNombre() { return nombre; }

    public boolean isSeleccion() { return seleccion; }

    public boolean isFecha() { return !seleccion; }

    // Nombre de cada opción → su id
    public Map<String, String> getOpciones() { return opciones; }
}
