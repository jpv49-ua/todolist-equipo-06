package madstodolist.model;

public enum EstadoTareaEnum {
    TODO("Por hacer"),
    IN_PROGRESS("En progreso"),
    DONE("Hecha"),
    // No se va a hacer (en GitHub, una issue cerrada como «not planned»). No se borra:
    // se oculta como las hechas y no cuenta como trabajo pendiente de nadie.
    DESCARTADA("Descartada");

    private final String descripcion;

    EstadoTareaEnum(String descripcion) {
        this.descripcion = descripcion;
    }

    // Hechas y descartadas: ya no hay que hacer nada con ellas
    public boolean isCerrada() {
        return this == DONE || this == DESCARTADA;
    }

    public String getDescripcion() {
        return descripcion;
    }
}
