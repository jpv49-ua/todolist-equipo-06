package madstodolist.github;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Los tokens de GitHub se guardan cifrados con AES-GCM y la clave de APP_CLAVE_CIFRADO
public class CifradoTokensTest {

    private static String clave(int bytes) {
        return Base64.getEncoder().encodeToString(new byte[bytes]);
    }

    @Test
    public void cifraYDescifra() {
        CifradoTokens cifrado = new CifradoTokens(clave(32));

        String cifrado1 = cifrado.cifra("gho_token");
        String cifrado2 = cifrado.cifra("gho_token");

        assertThat(cifrado.estaActivo()).isTrue();
        assertThat(cifrado1).doesNotContain("gho_token");
        // Cada vez con un vector de inicialización distinto
        assertThat(cifrado1).isNotEqualTo(cifrado2);
        assertThat(cifrado.descifra(cifrado1)).isEqualTo("gho_token");
        assertThat(cifrado.cifra(null)).isNull();
        assertThat(cifrado.descifra(null)).isNull();
    }

    @Test
    public void conOtraClaveNoSeDescifra() {
        String cifradoConUna = new CifradoTokens(clave(32)).cifra("gho_token");
        byte[] otra = new byte[32];
        otra[0] = 1;

        CifradoTokens conOtra = new CifradoTokens(Base64.getEncoder().encodeToString(otra));

        assertThatThrownBy(() -> conOtra.descifra(cifradoConUna)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    public void sinClaveNoEstaActivoYUnaClaveMalFormadaEsUnError() {
        assertThat(new CifradoTokens("").estaActivo()).isFalse();
        assertThat(new CifradoTokens("  ").estaActivo()).isFalse();
        assertThatThrownBy(() -> new CifradoTokens("").cifra("x")).isInstanceOf(IllegalStateException.class);
        // Tiene que ser de 32 bytes (openssl rand -base64 32)
        assertThatThrownBy(() -> new CifradoTokens(clave(16))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CifradoTokens("esto no es base64!")).isInstanceOf(IllegalArgumentException.class);
    }
}
