package madstodolist.github;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

// Tarjeta (item) de un tablero de GitHub Projects con una issue: la opción elegida de cada campo
// de selección y la fecha de cada campo de fecha (por id del campo)
public class TarjetaGitHub {

    private final String itemId;
    private final String repo;
    private final int numero;
    private final LocalDateTime actualizadaEn;
    private final Map<String, String> opciones = new HashMap<>();
    private final Map<String, LocalDate> fechas = new HashMap<>();

    public TarjetaGitHub(String itemId, String repo, int numero, LocalDateTime actualizadaEn) {
        this.itemId = itemId;
        this.repo = repo;
        this.numero = numero;
        this.actualizadaEn = actualizadaEn;
    }

    public TarjetaGitHub opcion(String campo, String opcion) { opciones.put(campo, opcion); return this; }

    public TarjetaGitHub fecha(String campo, LocalDate fecha) { fechas.put(campo, fecha); return this; }

    public String getItemId() { return itemId; }

    // Repositorio de la issue («dueño/nombre»)
    public String getRepo() { return repo; }

    public int getNumero() { return numero; }

    public LocalDateTime getActualizadaEn() { return actualizadaEn; }

    public String getOpcion(String campo) { return opciones.get(campo); }

    public LocalDate getFecha(String campo) { return fechas.get(campo); }
}
