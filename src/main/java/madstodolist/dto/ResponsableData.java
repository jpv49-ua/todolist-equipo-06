package madstodolist.dto;

import java.io.Serializable;
import java.util.Objects;

// Un responsable de una tarea de equipo, con lo necesario para mostrarlo: su nombre (o su
// email si no tiene) y su avatar (iniciales y color, los mismos que en el reparto)
public class ResponsableData implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String nombre;
    private String email;
    private String githubLogin;

    public ResponsableData() {}

    public ResponsableData(Long id, String nombre, String email, String githubLogin) {
        this.id = id;
        this.nombre = nombre != null && !nombre.isBlank() ? nombre.trim() : email;
        this.email = email;
        this.githubLogin = githubLogin;
    }

    public Long getId() { return id; }

    public String getNombre() { return nombre; }

    public String getEmail() { return email; }

    public String getGithubLogin() { return githubLogin; }

    public String getIniciales() {
        return AvatarMiembro.iniciales(nombre, email);
    }

    // Clase CSS del color del avatar
    public String getClaseColor() {
        return "avatar-color-" + AvatarMiembro.color(id);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ResponsableData)) return false;
        return Objects.equals(id, ((ResponsableData) o).id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
