package co.edu.uco.asistenciasuco.architecture;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * DEUDA-001 P3 (TD-105, decision 2026-12-05): las pruebas de integracion que dependen de red externa o de variables de entorno
 * propias del puesto (sin fixture natural) se etiquetan {@code @Tag("live")} y el pom las excluye por defecto de failsafe. Dentro
 * de ellas la ausencia del entorno es un fallo explicito ({@code fail(...)}), nunca una omision.
 *
 * <p>Regla: toda clase {@code *IT} que lea una variable de entorno o cree un {@code HttpClient} (salvo lineas de aserciones sobre
 * variables que el propio gate define) debe llevar {@code @Tag("live")} y contener al menos un {@code fail(}. Ademas, las clases del
 * inventario de TD-105 (red externa / entorno) deben estar etiquetadas.</p>
 */
class PruebasLiveEtiquetadasArchitectureTest {

    private static final Path RAIZ_PRUEBAS = Path.of("src", "test", "java");
    private static final Pattern DEPENDE_DEL_ENTORNO = Pattern.compile("System\\.getenv\\(|HttpClient\\.new");
    private static final Pattern ETIQUETA_LIVE = Pattern.compile("@Tag\\(\\s*\"live\"\\s*\\)");
    private static final Pattern FALLO_EXPLICITO = Pattern.compile("\\bfail\\(");

    /** Inventario de TD-105: sin fixture natural (red externa o servicios vivos de otro equipo). */
    private static final List<String> LIVE_OBLIGATORIAS = List.of(
            "CalendarioFestivosContrasteIT.java", "MessageUcoLabLiveIT.java", "AzureCloudIntegrationIT.java");

    @Test
    @DisplayName("TD-105: las clases IT que usan red externa o variables de entorno llevan @Tag(\"live\") y fallan explicito")
    void las_pruebas_dependientes_del_entorno_son_live_y_fallan_explicito() throws IOException {
        final List<String> infracciones = new ArrayList<>();
        try (Stream<Path> archivos = Files.walk(RAIZ_PRUEBAS)) {
            for (final Path ruta : archivos.filter(r -> r.getFileName().toString().endsWith("IT.java")).sorted().toList()) {
                final String fuente = Files.readString(ruta, StandardCharsets.UTF_8);
                final String nombre = ruta.getFileName().toString();
                final boolean dependeDelEntorno = fuente.lines()
                        .filter(l -> !l.stripLeading().startsWith("//") && !l.stripLeading().startsWith("*"))
                        .filter(l -> !l.contains("assert") && !l.contains("assume"))
                        .anyMatch(l -> DEPENDE_DEL_ENTORNO.matcher(l).find());
                if (dependeDelEntorno || LIVE_OBLIGATORIAS.contains(nombre)) {
                    if (!ETIQUETA_LIVE.matcher(fuente).find()) {
                        infracciones.add(nombre + ": falta @Tag(\"live\")");
                    }
                    if (!FALLO_EXPLICITO.matcher(fuente).find()) {
                        infracciones.add(nombre + ": la ausencia del entorno debe producir fail(...) explicito");
                    }
                }
            }
        }
        assertTrue(infracciones.isEmpty(), () -> "Pruebas dependientes del entorno mal etiquetadas:\n" + String.join("\n", infracciones));
    }
}
