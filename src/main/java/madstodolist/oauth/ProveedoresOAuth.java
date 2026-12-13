package madstodolist.oauth;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

// Proveedores de inicio de sesión de la aplicación (GitHub y Google)
@Component
public class ProveedoresOAuth {

    private final List<ProveedorOAuth> proveedores;

    public ProveedoresOAuth(List<ProveedorOAuth> proveedores) {
        this.proveedores = proveedores;
    }

    // Los que tienen client id y secret: son los que salen como botones en el login
    public List<ProveedorOAuth> configurados() {
        return proveedores.stream()
                .filter(ProveedorOAuth::isConfigurado)
                .sorted((a, b) -> a.getNombre().compareTo(b.getNombre()))
                .collect(Collectors.toList());
    }

    public Optional<ProveedorOAuth> configurado(String id) {
        return configurados().stream().filter(p -> p.getId().equals(id)).findFirst();
    }
}
