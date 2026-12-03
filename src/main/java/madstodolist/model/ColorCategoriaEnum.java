package madstodolist.model;

// Colores que se pueden elegir para una categoría. Todos tienen
// contraste suficiente para escribir encima en blanco.
public enum ColorCategoriaEnum {
    GRIS("Gris", "#5a6268"),
    AZUL("Azul", "#0062cc"),
    VERDE("Verde", "#1e7e34"),
    ROJO("Rojo", "#c82333"),
    NARANJA("Naranja", "#c35400"),
    MORADO("Morado", "#6f42c1"),
    ROSA("Rosa", "#b8236e"),
    TURQUESA("Turquesa", "#117a8b");

    private final String descripcion;
    private final String hex;

    ColorCategoriaEnum(String descripcion, String hex) {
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
