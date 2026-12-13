package madstodolist.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

public class EntornoInfoTest {

    private EntornoInfo entorno(String url, String... perfiles) {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles(perfiles);
        return new EntornoInfo(environment, url, "1.4.0-SNAPSHOT");
    }

    @Test
    public void describeBaseDatosH2EnMemoria() {
        assertThat(EntornoInfo.describirBaseDatos("jdbc:h2:mem:dev")).isEqualTo("H2 en memoria (dev)");
    }

    @Test
    public void describeBaseDatosPostgres() {
        assertThat(EntornoInfo.describirBaseDatos("jdbc:postgresql://localhost:5432/mads"))
                .isEqualTo("PostgreSQL (localhost:5432/mads)");
    }

    @Test
    public void describeBaseDatosPostgresSinParametros() {
        // Los parámetros pueden llevar datos sensibles (p.ej. password=...): no se muestran
        assertThat(EntornoInfo.describirBaseDatos("jdbc:postgresql://postgres-prod:5432/mads?password=secreto"))
                .isEqualTo("PostgreSQL (postgres-prod:5432/mads)");
    }

    @Test
    public void describeBaseDatosDesconocida() {
        assertThat(EntornoInfo.describirBaseDatos("jdbc:mysql://localhost/mads")).isEqualTo("mysql");
        assertThat(EntornoInfo.describirBaseDatos("")).isEqualTo("desconocida");
        assertThat(EntornoInfo.describirBaseDatos(null)).isEqualTo("desconocida");
    }

    @Test
    public void perfilYEtiquetaEnDev() {
        EntornoInfo entorno = entorno("jdbc:h2:mem:dev", "dev");
        assertThat(entorno.getPerfil()).isEqualTo("dev");
        assertThat(entorno.getBaseDatos()).isEqualTo("H2 en memoria (dev)");
        assertThat(entorno.getEtiqueta()).isEqualTo("dev · H2");
        assertThat(entorno.isProduccion()).isFalse();
    }

    @Test
    public void perfilYEtiquetaEnPostgres() {
        EntornoInfo entorno = entorno("jdbc:postgresql://localhost:5432/mads", "postgres");
        assertThat(entorno.getEtiqueta()).isEqualTo("postgres · PostgreSQL");
        assertThat(entorno.isProduccion()).isFalse();
    }

    @Test
    public void postgresProdEsProduccion() {
        EntornoInfo entorno = entorno("jdbc:postgresql://localhost:5432/mads", "postgres-prod");
        assertThat(entorno.getPerfil()).isEqualTo("postgres-prod");
        assertThat(entorno.isProduccion()).isTrue();
    }

    @Test
    public void sinPerfilActivoEsDefault() {
        EntornoInfo entorno = entorno("jdbc:h2:mem:test");
        assertThat(entorno.getPerfil()).isEqualTo("default");
        assertThat(entorno.getEtiqueta()).isEqualTo("default · H2");
        assertThat(entorno.isProduccion()).isFalse();
    }
}
