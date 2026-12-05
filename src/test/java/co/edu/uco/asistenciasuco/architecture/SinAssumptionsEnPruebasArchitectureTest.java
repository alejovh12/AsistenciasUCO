package co.edu.uco.asistenciasuco.architecture;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * DEUDA-001 P3 (TD-105): ninguna prueba omite en silencio. Una condicion de entorno que falta debe resolverse con un fixture propio
 * que la cree o con un fallo explicito (assertion o {@code fail}), nunca con {@code Assumptions}, porque la omision deja el resultado
 * en verde y oculta regresiones.
 *
 * <p>La regla escanea los fuentes de {@code src/test/java} (sin comentarios ni literales de texto) y falla si encuentra el uso de la
 * clase de JUnit o de AssertJ para suposiciones, o cualquier llamada de la familia {@code assume*}. La unica clase excluida es esta,
 * que necesita nombrar el patron para buscarlo.</p>
 */
class SinAssumptionsEnPruebasArchitectureTest {

    private static final Path RAIZ_PRUEBAS = Path.of("src", "test", "java");
    private static final String ESTA_CLASE = "SinAssumptionsEnPruebasArchitectureTest.java";

    private static final Pattern USO_DE_ASSUMPTIONS = Pattern.compile("\\bAssumptions\\b");
    private static final Pattern LLAMADA_ASSUME = Pattern.compile("\\bassume(?:True|False|That|NoException)?\\s*\\(");
    private static final Pattern COMENTARIO_DE_BLOQUE = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);
    private static final Pattern COMENTARIO_DE_LINEA = Pattern.compile("//[^\\r\\n]*");
    private static final Pattern BLOQUE_DE_TEXTO = Pattern.compile("\"\"\".*?\"\"\"", Pattern.DOTALL);
    private static final Pattern LITERAL_DE_TEXTO = Pattern.compile("\"(?:\\\\.|[^\"\\\\\\r\\n])*\"");

    @Test
    @DisplayName("TD-105: src/test no contiene Assumptions ni llamadas assume*")
    void ninguna_prueba_omite_en_silencio() throws IOException {
        final List<String> infracciones = new ArrayList<>();
        try (Stream<Path> archivos = Files.walk(RAIZ_PRUEBAS)) {
            archivos.filter(ruta -> ruta.toString().endsWith(".java"))
                    .filter(ruta -> !ruta.getFileName().toString().equals(ESTA_CLASE))
                    .sorted()
                    .forEach(ruta -> infracciones.addAll(infraccionesDe(ruta)));
        }

        assertTrue(infracciones.isEmpty(), () -> infracciones.size() + " uso(s) de Assumptions/assume* en src/test "
                + "(cada uno debe pasar a fixture propio o a fallo explicito):\n" + String.join("\n", infracciones));
    }

    private static List<String> infraccionesDe(final Path ruta) {
        final String fuente;
        try {
            fuente = Files.readString(ruta, StandardCharsets.UTF_8);
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
        final String limpio = sinTextoNiComentarios(fuente);
        final List<String> encontradas = new ArrayList<>();
        final String[] lineas = limpio.split("\\R", -1);
        for (int i = 0; i < lineas.length; i++) {
            if (USO_DE_ASSUMPTIONS.matcher(lineas[i]).find() || LLAMADA_ASSUME.matcher(lineas[i]).find()) {
                encontradas.add(RAIZ_PRUEBAS.relativize(ruta) + ":" + (i + 1));
            }
        }
        return encontradas;
    }

    /** Conserva los saltos de linea para que los numeros de linea coincidan con el archivo original. */
    private static String sinTextoNiComentarios(final String fuente) {
        String resultado = conservandoLineas(BLOQUE_DE_TEXTO, fuente);
        resultado = conservandoLineas(LITERAL_DE_TEXTO, resultado);
        resultado = conservandoLineas(COMENTARIO_DE_BLOQUE, resultado);
        return COMENTARIO_DE_LINEA.matcher(resultado).replaceAll("");
    }

    private static String conservandoLineas(final Pattern patron, final String texto) {
        return patron.matcher(texto).replaceAll(coincidencia ->
                Matcher.quoteReplacement(coincidencia.group().replaceAll("[^\\r\\n]", "")));
    }
}
