package madstodolist.github;

import java.util.List;
import java.util.stream.Collectors;

// Tablero de GitHub Projects con los campos que la app sabe usar
public class ProyectoGitHub {

    private final String id;
    private final String titulo;
    private final String url;
    private final List<CampoGitHub> campos;

    public ProyectoGitHub(String id, String titulo, String url, List<CampoGitHub> campos) {
        this.id = id;
        this.titulo = titulo;
        this.url = url;
        this.campos = List.copyOf(campos);
    }

    public String getId() { return id; }

    public String getTitulo() { return titulo; }

    public String getUrl() { return url; }

    public List<CampoGitHub> getCampos() { return campos; }

    public List<CampoGitHub> getCamposSeleccion() {
        return campos.stream().filter(CampoGitHub::isSeleccion).collect(Collectors.toList());
    }

    public List<CampoGitHub> getCamposFecha() {
        return campos.stream().filter(CampoGitHub::isFecha).collect(Collectors.toList());
    }

    public CampoGitHub campo(String id) {
        return campos.stream().filter(c -> c.getId().equals(id)).findFirst().orElse(null);
    }
}
