package madstodolist.service;

import madstodolist.model.Categoria;
import madstodolist.model.ColorCategoriaEnum;
import madstodolist.model.Tarea;
import madstodolist.model.Usuario;
import madstodolist.repository.CategoriaRepository;
import madstodolist.repository.TareaRepository;
import madstodolist.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;

@Service
// Se ejecuta solo si el perfil activo es 'dev'
@Profile("dev")
public class InitDbService {

    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private TareaRepository tareaRepository;
    @Autowired
    private CategoriaRepository categoriaRepository;

    // Se ejecuta tras crear el contexto de la aplicación
    // para inicializar la base de datos
    @PostConstruct
    public void initDatabase() {
        Usuario usuario = new Usuario("user@ua");
        usuario.setNombre("Usuario Ejemplo");
        usuario.setPassword("123");
        usuarioRepository.save(usuario);

        Categoria personal = new Categoria(usuario, "Personal");
        personal.setColor(ColorCategoriaEnum.AZUL);
        categoriaRepository.save(personal);
        Categoria tramites = new Categoria(usuario, "Trámites");
        tramites.setColor(ColorCategoriaEnum.NARANJA);
        categoriaRepository.save(tramites);

        Tarea tarea1 = new Tarea(usuario, "Lavar coche");
        tarea1.setCategoria(personal);
        tareaRepository.save(tarea1);

        Tarea tarea2 = new Tarea(usuario, "Renovar DNI");
        tarea2.setCategoria(tramites);
        tareaRepository.save(tarea2);
    }

}
