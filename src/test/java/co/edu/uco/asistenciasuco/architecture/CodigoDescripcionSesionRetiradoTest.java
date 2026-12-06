package co.edu.uco.asistenciasuco.architecture;

import co.edu.uco.asistenciasuco.application.features.sesion.exception.SesionErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * DEUDA-001 P3 (TD-034): {@code ERR_DESCRIPCION_SESION_LONGITUD_INVALIDA} quedo muerta cuando LB-001B.1 retiro {@code descripcion} del
 * contrato de la sesion. Ya no puede existir en {@code src/main}: ni la constante de {@link SesionErrorCode}, ni su mapeo de
 * catalogo ({@code application.yml}, ERR037), ni ninguna otra referencia.
 */
class CodigoDescripcionSesionRetiradoTest {

    private static final String CODIGO = "ERR_DESCRIPCION_SESION_LONGITUD_INVALIDA";
    private static final Path RAIZ_MAIN = Path.of("src", "main");

    @Test
    @DisplayName("TD-034: SesionErrorCode ya no declara la constante")
    void la_constante_ya_no_existe() {
        final boolean existe = Arrays.stream(SesionErrorCode.values()).anyMatch(valor -> CODIGO.equals(valor.name()) || CODIGO.equals(valor.code()));
        assertFalse(existe, CODIGO + " debe retirarse de SesionErrorCode.");
    }

    @Test
    @DisplayName("TD-034: ningun archivo de src/main (java, yml, recursos) referencia el codigo")
    void ningun_archivo_de_main_referencia_el_codigo() throws IOException {
        final List<String> referencias = new ArrayList<>();
        try (Stream<Path> archivos = Files.walk(RAIZ_MAIN)) {
            archivos.filter(Files::isRegularFile)
                    .filter(ruta -> ruta.toString().matches(".*\\.(java|yml|yaml|properties|json|psv|sql|md)$"))
                    .sorted()
                    .forEach(ruta -> {
                        try {
                            final List<String> lineas = Files.readAllLines(ruta, StandardCharsets.UTF_8);
                            for (int i = 0; i < lineas.size(); i++) {
                                if (lineas.get(i).contains(CODIGO)) {
                                    referencias.add(ruta + ":" + (i + 1));
                                }
                            }
                        } catch (final IOException e) {
                            throw new java.io.UncheckedIOException(e);
                        }
                    });
        }
        assertTrue(referencias.isEmpty(), () -> "Referencias a " + CODIGO + " en src/main:\n" + String.join("\n", referencias));
    }
}
