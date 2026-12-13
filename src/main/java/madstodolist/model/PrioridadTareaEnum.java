package madstodolist.model;

// Prioridades de una tarea. Todos los colores tienen
// contraste suficiente para escribir encima en blanco.
public enum PrioridadTareaEnum {
    BAJA("Baja", "#1e7e34"),
    MEDIA("Media", "#c35400"),
    ALTA("Alta", "#c82333");

    private final String descripcion;
    private final String hex;

    PrioridadTareaEnum(String descripcion, String hex) {
        this.descripcion = descripcion;
        this.hex = hex;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public String getHex() {
        return hex;
    }
}
