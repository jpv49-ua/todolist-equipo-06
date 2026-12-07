package madstodolist.repository;

import madstodolist.model.Categoria;
import madstodolist.model.Equipo;
import madstodolist.model.Tarea;
import madstodolist.model.Usuario;
import madstodolist.model.ColorCategoriaEnum;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class CategoriaTest {

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    EquipoRepository equipoRepository;

    @Autowired
    TareaRepository tareaRepository;

    @Autowired
    CategoriaRepository categoriaRepository;

    //
    // Tests del modelo en memoria
    //

    @Test
    public void crearCategoriaDeUsuario() {
        // GIVEN un usuario en memoria
        Usuario usuario = new Usuario("user@ua");

        // WHEN se crea una categoría para él
        Categoria categoria = new Categoria(usuario, "Personal");

        // THEN la categoría tiene el nombre y el usuario, y no tiene equipo
        assertThat(categoria.getNombre()).isEqualTo("Personal");
        assertThat(categoria.getUsuario()).isEqualTo(usuario);
        assertThat(categoria.getEquipo()).isNull();
    }

    @Test
    public void crearCategoriaDeEquipo() {
        Equipo equipo = new Equipo("Proyecto P1");

        Categoria categoria = new Categoria(equipo, "Backend");

        assertThat(categoria.getNombre()).isEqualTo("Backend");
        assertThat(categoria.getEquipo()).isEqualTo(equipo);
        assertThat(categoria.getUsuario()).isNull();
    }

    //
    // Tests con la base de datos
    //

    @Test
    @Transactional
    public void guardarCategoriaEnBaseDatos() {
        // GIVEN un usuario en la BD
        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);

        // WHEN se guarda una categoría suya
        Categoria categoria = new Categoria(usuario, "Personal");
        categoriaRepository.save(categoria);

        // THEN se le asigna un id y se recupera con sus datos
        assertThat(categoria.getId()).isNotNull();
        Categoria categoriaBD = categoriaRepository.findById(categoria.getId()).orElse(null);
        assertThat(categoriaBD.getNombre()).isEqualTo("Personal");
        assertThat(categoriaBD.getUsuario()).isEqualTo(usuario);
    }

    @Test
    @Transactional
    public void guardarTareaConCategoriaEnBaseDatos() {
        // GIVEN un usuario con una categoría
        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);
        Categoria categoria = new Categoria(usuario, "Trámites");
        categoriaRepository.save(categoria);

        // WHEN se guarda una tarea con esa categoría
        Tarea tarea = new Tarea(usuario, "Renovar DNI");
        tarea.getCategorias().add(categoria);
        tareaRepository.save(tarea);

        // THEN al recuperarla tiene la categoría
        Tarea tareaBD = tareaRepository.findById(tarea.getId()).orElse(null);
        assertThat(tareaBD.getCategorias()).containsExactly(categoria);
    }

    @Test
    @Transactional
    public void buscarCategoriasPorUsuarioYPorEquipoOrdenadasPorNombre() {
        // GIVEN dos usuarios y un equipo, cada uno con sus categorías
        Usuario usuario = new Usuario("user@ua");
        Usuario otro = new Usuario("otro@ua");
        usuarioRepository.save(usuario);
        usuarioRepository.save(otro);
        Equipo equipo = new Equipo("Proyecto P1");
        equipoRepository.save(equipo);

        categoriaRepository.save(new Categoria(usuario, "Trámites"));
        categoriaRepository.save(new Categoria(usuario, "Casa"));
        categoriaRepository.save(new Categoria(otro, "Ocio"));
        categoriaRepository.save(new Categoria(equipo, "Backend"));

        // WHEN se buscan las categorías de cada propietario
        List<Categoria> delUsuario = categoriaRepository.findByUsuarioIdOrderByNombreAsc(usuario.getId());
        List<Categoria> delEquipo = categoriaRepository.findByEquipoIdOrderByNombreAsc(equipo.getId());

        // THEN solo aparecen las suyas, ordenadas por nombre
        assertThat(delUsuario).extracting(Categoria::getNombre).containsExactly("Casa", "Trámites");
        assertThat(delEquipo).extracting(Categoria::getNombre).containsExactly("Backend");
        assertThat(categoriaRepository.existsByUsuarioIdAndNombreIgnoreCase(usuario.getId(), "casa")).isTrue();
        assertThat(categoriaRepository.existsByUsuarioIdAndNombreIgnoreCase(otro.getId(), "casa")).isFalse();
        assertThat(categoriaRepository.existsByEquipoIdAndNombreIgnoreCase(equipo.getId(), "BACKEND")).isTrue();
    }

    @Test
    @Transactional
    public void buscarTareasPorCategoria() {
        // GIVEN un usuario con dos tareas, solo una de ellas en la categoría
        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);
        Categoria categoria = new Categoria(usuario, "Casa");
        categoriaRepository.save(categoria);
        Tarea conCategoria = new Tarea(usuario, "Lavar coche");
        conCategoria.getCategorias().add(categoria);
        tareaRepository.save(conCategoria);
        tareaRepository.save(new Tarea(usuario, "Renovar DNI"));

        // WHEN se filtran sus tareas por la categoría
        List<Tarea> tareas = tareaRepository
                .findByUsuarioIdAndEquipoIsNullAndCategoriasIdOrderByIdAsc(usuario.getId(), categoria.getId());

        // THEN solo aparece la tarea de esa categoría
        assertThat(tareas).containsExactly(conCategoria);
        assertThat(tareaRepository.findByCategoriasId(categoria.getId())).containsExactly(conCategoria);
    }

    //
    // Color de las categorías
    //

    @Test
    public void unaCategoriaNuevaTieneColorGrisPorDefecto() {
        Categoria categoria = new Categoria(new Usuario("user@ua"), "Casa");

        assertThat(categoria.getColor()).isEqualTo(ColorCategoriaEnum.GRIS);
    }

    @Test
    @Transactional
    public void guardarColorDeCategoriaEnBaseDatos() {
        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);
        Categoria categoria = new Categoria(usuario, "Coche");
        categoria.setColor(ColorCategoriaEnum.ROJO);
        categoriaRepository.save(categoria);

        Categoria categoriaBD = categoriaRepository.findById(categoria.getId()).orElse(null);
        assertThat(categoriaBD.getColor()).isEqualTo(ColorCategoriaEnum.ROJO);
        assertThat(categoriaBD.getColor().getHex()).startsWith("#");
    }
}
