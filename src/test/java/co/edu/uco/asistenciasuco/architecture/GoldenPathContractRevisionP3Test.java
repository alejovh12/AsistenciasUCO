package co.edu.uco.asistenciasuco.architecture;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * DEUDA-001 P3, revision formal del contrato congelado {@code BACKEND_GOLDEN_PATH_CONTRACT.md}:
 * <ul>
 *   <li>TD-CULM001-A-03: la tabla de la seccion G enumera {@code SES_017} (solape de sesiones) entre los origenes de
 *       {@code VALIDATION_ERROR} (HTTP 400).</li>
 *   <li>TD-076: el campo {@code horasDictadas} del consolidado se documenta como "horas dictadas por grupo".</li>
 *   <li>WORM: el {@code .sha256} adyacente coincide con el contenido del contrato.</li>
 * </ul>
 */
class GoldenPathContractRevisionP3Test {

    private static final Path CONTRATO = Path.of("docs", "contracts", "BACKEND_GOLDEN_PATH_CONTRACT.md");
    private static final Path FIRMA = Path.of("docs", "contracts", "BACKEND_GOLDEN_PATH_CONTRACT.sha256");

    @Test
    @DisplayName("TD-CULM001-A-03: la tabla G enumera SES_017 como origen de VALIDATION_ERROR 400")
    void la_tabla_g_enumera_ses_017() throws IOException {
        final List<String> lineas = Files.readAllLines(CONTRATO, StandardCharsets.UTF_8);
        final int inicio = indiceDe(lineas, "## G.");
        final int fin = lineas.subList(inicio + 1, lineas.size()).stream().filter(l -> l.startsWith("## ")).findFirst()
                .map(l -> lineas.indexOf(l)).orElse(lineas.size());
        final List<String> filas = lineas.subList(inicio, fin).stream().filter(l -> l.startsWith("|")).toList();

        assertTrue(filas.stream().anyMatch(f -> f.contains("VALIDATION_ERROR") && f.contains("400") && f.contains("SES_017")),
                "La seccion G debe listar SES_017 en la fila de VALIDATION_ERROR (400). Filas: " + filas);
    }

    @Test
    @DisplayName("TD-076: el contrato aclara que horasDictadas del consolidado son horas dictadas por grupo")
    void el_contrato_aclara_horas_dictadas_por_grupo() throws IOException {
        final String contrato = Files.readString(CONTRATO, StandardCharsets.UTF_8);
        final boolean aclarado = contrato.lines().anyMatch(l -> l.contains("horasDictadas")
                && l.toLowerCase().contains("horas dictadas por grupo") && l.toLowerCase().contains("consolidado"));
        assertTrue(aclarado, "Una misma linea del contrato debe nombrar `horasDictadas`, el consolidado y 'horas dictadas por grupo'.");
    }

    @Test
    @DisplayName("WORM: el sha256 adyacente coincide con el contrato")
    void la_firma_coincide_con_el_contrato() throws Exception {
        final String esperado = Files.readString(FIRMA, StandardCharsets.UTF_8).trim().split("\\s+")[0].toLowerCase();
        final String real = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(CONTRATO)));
        assertEquals(esperado, real, "El .sha256 debe reflejar el contrato vigente.");
    }

    private static int indiceDe(final List<String> lineas, final String prefijo) {
        for (int i = 0; i < lineas.size(); i++) {
            if (lineas.get(i).startsWith(prefijo)) {
                return i;
            }
        }
        throw new NoSuchElementException("No existe la seccion " + prefijo);
    }
}
