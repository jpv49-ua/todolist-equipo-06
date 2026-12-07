package madstodolist.github;

// Repositorio de GitHub: «dueño/nombre», si es público y si el usuario puede escribir en él
public class RepoGitHub {

    private final String nombreCompleto;
    private final boolean publico;
    private final boolean puedeEscribir;

    public RepoGitHub(String nombreCompleto, boolean publico, boolean puedeEscribir) {
        this.nombreCompleto = nombreCompleto;
        this.publico = publico;
        this.puedeEscribir = puedeEscribir;
    }

    public String getNombreCompleto() { return nombreCompleto; }

    public boolean isPublico() { return publico; }

    public boolean isPuedeEscribir() { return puedeEscribir; }
}
