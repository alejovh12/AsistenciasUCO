package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.error;

import co.edu.uco.asistenciasuco.crosscutting.exception.ErrorDefinition;
import co.edu.uco.asistenciasuco.crosscutting.exception.ErrorKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TD-131 (DEUDA-002 A): paridad entre TODOS los codigos que la BD emite con {@code DBCODE=<codigo>} y el clasificador del backend.
 *
 * <p>El inventario versionado {@code /dbcode/codigos_dbcode_bd.txt} lo genera {@code scripts/testing/inventario_codigos_bd.py}
 * desde el repo de BD. Si el arbol de la BD esta disponible (propiedad de sistema {@code uco.bd.path}, variable
 * {@code UCO_BD_PATH} o {@code ../GestioAsistenciaDB}) la prueba tambien extrae los codigos del arbol y exige que el
 * inventario versionado este al dia; en CI el repo de BD no esta y se usa solo el inventario.</p>
 *
 * <p>Excepciones justificadas: los codigos cuyo tipo de catalogo es SUCCESS, INFORMATIVO o INFO son mensajes de exito o de
 * vista previa que el SP devuelve con {@code estadoResultado = 1}; nunca llegan al clasificador porque no son un rechazo.</p>
 */
class DbCodesParidadInventarioTd131Test {

    private static final String RECURSO = "/dbcode/codigos_dbcode_bd.txt";
    /** Excepciones justificadas: tipos de catalogo que no son rechazo ni fallo (GEN_004/GEN_005, TOM_008..TOM_011, REC_001...). */
    private static final Set<String> TIPOS_SIN_RECHAZO = Set.of("SUCCESS", "INFORMATIVO", "INFO");
    private static final Set<String> TIPOS_TECNICOS = Set.of("SYSTEM_ERROR", "TECHNICAL_ERROR");

    private static final Pattern TUPLA = Pattern.compile(
            "^\\s*\\(\\s*'([A-Za-z][A-Za-z0-9_]*_[A-Za-z0-9_]+)'\\s*,\\s*'([A-Z_]+)'\\s*,\\s*'(?:BAJO|MEDIO|ALTO|CRITICO)'",
            Pattern.MULTILINE);
    private static final Pattern LITERAL = Pattern.compile(
            "@p_codigo\\s*=\\s*'([A-Z0-9_]+)'|DBCODE=([A-Z0-9_]+)|'([A-Z]{2,5}_[0-9]{3})'|'(ERR_[A-Z0-9_]+)'");
    private static final Pattern CODIGO_VALIDO = Pattern.compile("^(?:[A-Z]{2,5}_[0-9]{3}|ERR_[A-Z0-9_]+)$");

    private record Fila(String codigo, String tipo) {
    }

    private static List<Fila> inventario() {
        final List<Fila> filas = new ArrayList<>();
        try (InputStream in = DbCodesParidadInventarioTd131Test.class.getResourceAsStream(RECURSO)) {
            assertTrue(in != null, "Falta el recurso " + RECURSO + " (python scripts/testing/inventario_codigos_bd.py <repo-BD>)");
            for (final String linea : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                if (linea.isBlank() || linea.startsWith("#")) {
                    continue;
                }
                final String[] partes = linea.split(";");
                filas.add(new Fila(partes[0].strip(), partes[1].strip()));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return filas;
    }

    static Stream<Arguments> rechazosEmitidos() {
        return inventario().stream()
                .filter(f -> !TIPOS_SIN_RECHAZO.contains(f.tipo()))
                .map(f -> Arguments.of(f.codigo(), f.tipo()));
    }

    private static String tecnico(final String codigo) {
        return "DBCODE=" + codigo + "|detalle tecnico mutable";
    }

    @Test
    void el_inventario_trae_los_codigos_de_exito_y_los_de_rechazo_de_la_bd() {
        final Map<String, String> tipos = new TreeMap<>();
        inventario().forEach(f -> tipos.put(f.codigo(), f.tipo()));

        assertTrue(tipos.size() >= 280, "inventario demasiado corto: " + tipos.size());
        for (final String exito : List.of("GEN_004", "GEN_005", "ADS_001", "REC_001", "TOM_008", "TOM_009", "TOM_010", "TOM_011")) {
            assertTrue(TIPOS_SIN_RECHAZO.contains(tipos.get(exito)), exito + " debe figurar como mensaje de exito: " + tipos.get(exito));
        }
        for (final String rechazo : List.of("SEC_001", "SYS_001", "SES_032", "SES_033", "CAT_001", "CORR_001", "KPI_002", "FES_003", "AQR_006")) {
            assertTrue(tipos.containsKey(rechazo) && !TIPOS_SIN_RECHAZO.contains(tipos.get(rechazo)), "falta el rechazo " + rechazo);
        }
    }

    @ParameterizedTest(name = "{0} ({1}) tiene clasificacion en el backend")
    @MethodSource("rechazosEmitidos")
    void todo_codigo_de_rechazo_que_emite_la_bd_esta_clasificado(final String codigo, final String tipoCatalogo) {
        final ErrorDefinition definicion = DbFailureClassifier.classify(null, tecnico(codigo), null);

        assertNotEquals(DatabaseErrorCode.ERR_DB_UNCLASSIFIED.code(), definicion.code(),
                "El codigo " + codigo + " (" + tipoCatalogo + ") que emite la BD no esta en DbFailureClassifier");
    }

    @Test
    void los_tipos_exentos_son_solo_exito_o_informativos_y_ningun_rechazo_queda_fuera() {
        final List<String> exentosConTipoDeError = new ArrayList<>();
        final List<String> sinCatalogo = new ArrayList<>();
        for (final Fila fila : inventario()) {
            if ("SIN_CATALOGO".equals(fila.tipo())) {
                sinCatalogo.add(fila.codigo());
            }
            if (TIPOS_SIN_RECHAZO.contains(fila.tipo()) && TIPOS_TECNICOS.contains(fila.tipo())) {
                exentosConTipoDeError.add(fila.codigo());
            }
        }

        assertEquals(List.of(), exentosConTipoDeError);
        assertEquals(List.of(), sinCatalogo, "codigos que la BD emite sin fila en el catalogo de mensajes");
    }

    /**
     * Sin divergencias (decision del orquestador, DEUDA-002 A): el tipo del catalogo de la BD coincide con lo que publica el backend.
     * Un tipo tecnico (SYSTEM_ERROR, TECHNICAL_ERROR) se publica como {@code ErrorKind.TECHNICAL}; los demas, como no tecnico.
     * CORR_001, KPI_002, FES_003 y FES_009 son TECHNICAL_ERROR en la BD (migracion 106) y AQR_006 es BUSINESS_ERROR.
     */
    @ParameterizedTest(name = "{0} ({1}) no diverge del ErrorKind publicado")
    @MethodSource("rechazosEmitidos")
    void ningun_codigo_diverge_entre_el_tipo_del_catalogo_y_el_kind_publicado(final String codigo, final String tipoCatalogo) {
        final ErrorKind kind = DbFailureClassifier.classify(null, tecnico(codigo), null).kind();

        if (TIPOS_TECNICOS.contains(tipoCatalogo)) {
            assertEquals(ErrorKind.TECHNICAL, kind, codigo + " es tecnico en el catalogo de la BD (" + tipoCatalogo + ")");
        } else {
            assertNotEquals(ErrorKind.TECHNICAL, kind, codigo + " es de negocio en el catalogo de la BD (" + tipoCatalogo + ")");
        }
    }

    @Test
    void las_cinco_divergencias_de_td131_quedaron_alineadas_en_el_catalogo() {
        final Map<String, String> tipos = new TreeMap<>();
        inventario().forEach(f -> tipos.put(f.codigo(), f.tipo()));

        for (final String tecnico : List.of("CORR_001", "KPI_002", "FES_003", "FES_009")) {
            assertEquals("TECHNICAL_ERROR", tipos.get(tecnico), tecnico);
            assertEquals(ErrorKind.TECHNICAL, DbFailureClassifier.classify(null, tecnico(tecnico), null).kind(), tecnico);
        }
        assertEquals("BUSINESS_ERROR", tipos.get("AQR_006"));
        assertEquals(ErrorKind.CONFLICT, DbFailureClassifier.classify(null, tecnico("AQR_006"), null).kind());
    }

    @Test
    void el_inventario_versionado_esta_al_dia_con_el_arbol_de_la_bd_cuando_esta_disponible() throws IOException {
        final Path raiz = rutaDeLaBd();
        final Map<String, String> versionado = new TreeMap<>();
        inventario().forEach(f -> versionado.put(f.codigo(), f.tipo()));
        assertTrue(!versionado.isEmpty());
        if (!Files.isDirectory(raiz.resolve("schema"))) {
            return; // CI del backend: el repo de BD no esta; rige el inventario versionado.
        }

        assertEquals(extraerDelArbol(raiz), versionado,
                "El inventario versionado no coincide con el arbol de la BD (" + raiz.toAbsolutePath().normalize()
                        + "); regenerarlo con scripts/testing/inventario_codigos_bd.py");
    }

    private static Path rutaDeLaBd() {
        String ruta = System.getProperty("uco.bd.path");
        if (ruta == null || ruta.isBlank()) {
            ruta = System.getenv("UCO_BD_PATH");
        }
        return Path.of(ruta == null || ruta.isBlank() ? "../GestioAsistenciaDB" : ruta);
    }

    /** Misma logica que scripts/testing/inventario_codigos_bd.py. */
    private static Map<String, String> extraerDelArbol(final Path raiz) throws IOException {
        final Map<String, String> catalogo = new TreeMap<>();
        final List<Path> catalogos = new ArrayList<>(archivosSql(raiz.resolve("schema").resolve("seed"), null));
        catalogos.addAll(archivosSql(raiz.resolve("migrations"), "_up.sql"));
        for (final Path archivo : catalogos) {
            final Matcher m = TUPLA.matcher(Files.readString(archivo, StandardCharsets.UTF_8));
            while (m.find()) {
                catalogo.putIfAbsent(m.group(1), m.group(2));
            }
        }
        final Map<String, String> inventario = new TreeMap<>();
        for (final String carpeta : List.of("stored-procedures", "functions", "triggers")) {
            for (final Path archivo : archivosSql(raiz.resolve("schema").resolve(carpeta), null)) {
                final String texto = Files.readString(archivo, StandardCharsets.UTF_8).replace("﻿", "")
                        .lines().filter(l -> !l.strip().startsWith("--")).reduce((a, b) -> a + "\n" + b).orElse("");
                final Matcher m = LITERAL.matcher(texto);
                while (m.find()) {
                    for (int g = 1; g <= 4; g++) {
                        final String codigo = m.group(g);
                        if (codigo != null) {
                            if (CODIGO_VALIDO.matcher(codigo).matches()) {
                                inventario.put(codigo, catalogo.getOrDefault(codigo, "SIN_CATALOGO"));
                            }
                            break;
                        }
                    }
                }
            }
        }
        return inventario;
    }

    private static List<Path> archivosSql(final Path carpeta, final String sufijo) throws IOException {
        if (!Files.isDirectory(carpeta)) {
            return List.of();
        }
        try (Stream<Path> archivos = Files.list(carpeta)) {
            return archivos.filter(p -> p.getFileName().toString().endsWith(sufijo == null ? ".sql" : sufijo)).sorted().toList();
        }
    }
}
