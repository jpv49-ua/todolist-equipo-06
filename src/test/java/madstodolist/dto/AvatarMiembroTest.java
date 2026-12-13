package madstodolist.dto;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// Tests de las iniciales, el nombre corto y el color de los avatares de los miembros
public class AvatarMiembroTest {

    @Test
    public void lasInicialesSonLaPrimeraLetraDelNombreYDelUltimoApellido() {
        assertThat(AvatarMiembro.iniciales("Lucía Martín", "lucia@ua.es")).isEqualTo("LM");
        assertThat(AvatarMiembro.iniciales("ana garcía pérez", "ana@ua.es")).isEqualTo("AP");
    }

    @Test
    public void conUnaSolaPalabraSeUsanSusDosPrimerasLetras() {
        assertThat(AvatarMiembro.iniciales("Hugo", "hugo@ua.es")).isEqualTo("HU");
        assertThat(AvatarMiembro.iniciales("  Jo ", "jo@ua.es")).isEqualTo("JO");
    }

    @Test
    public void sinNombreLasInicialesSalenDelEmail() {
        assertThat(AvatarMiembro.iniciales(null, "pedro.lopez@ua.es")).isEqualTo("PE");
        assertThat(AvatarMiembro.iniciales("   ", "x@ua.es")).isEqualTo("X");
    }

    @Test
    public void elNombreCortoEsElNombreDePilaOElPrincipioDelEmail() {
        assertThat(AvatarMiembro.nombreCorto("Lucía Martín", "lucia@ua.es")).isEqualTo("Lucía");
        assertThat(AvatarMiembro.nombreCorto(null, "pedro.lopez@ua.es")).isEqualTo("pedro.lopez");
    }

    @Test
    public void elColorDependeDelIdYSiempreEsElMismo() {
        assertThat(AvatarMiembro.color(3L)).isEqualTo(3);
        assertThat(AvatarMiembro.color(13L)).isEqualTo(3);
        assertThat(AvatarMiembro.color(3L)).isNotEqualTo(AvatarMiembro.color(4L));
        assertThat(AvatarMiembro.color(null)).isEqualTo(0);
    }
}
