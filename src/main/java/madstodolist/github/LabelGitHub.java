package madstodolist.github;

// Label de un repositorio de GitHub: su id (no cambia al renombrarla), su nombre y su color
// (hexadecimal sin #, como lo da GitHub)
public class LabelGitHub {

    private final String id;
    private final String nombre;
    private final String color;

    public LabelGitHub(String id, String nombre, String color) {
        this.id = id;
        this.nombre = nombre;
        this.color = color;
    }

    public String getId() { return id; }

    public String getNombre() { return nombre; }

    public String getColor() { return color; }
}
