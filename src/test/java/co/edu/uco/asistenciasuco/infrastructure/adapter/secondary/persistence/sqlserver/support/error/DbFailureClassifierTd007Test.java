package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.error;

import co.edu.uco.asistenciasuco.application.features.admin.exception.CatalogoErrorCode;
import co.edu.uco.asistenciasuco.crosscutting.exception.ErrorDefinition;
import co.edu.uco.asistenciasuco.crosscutting.exception.ErrorKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TD-007 (DEUDA-001 P3b), fase RED. La BD (DEUDA-001 P2) garantiza un unico {@code DBCODE=<codigo>|...} en todo rechazo de negocio y
 * {@code DBCODE=SYS_001|[CORRELATION_ID=..]...} en los errores nativos de los SP de comando. El backend debe clasificar CADA codigo
 * que emite la BD sin respaldo heuristico por texto.
 *
 * <p>Inventario: {@code src/test/resources/td007/db-error-codes.csv}, generado con
 * {@code docs/work-items/DEUDA-001-P3b-td007/generar_inventario_codigos_bd.py} (ver RED.md para regenerarlo).</p>
 */
class DbFailureClassifierTd007Test {

    private static final String RECURSO = "/td007/db-error-codes.csv";
    /** Codigos cuyo significado depende del SP publico (operation); se prueban aparte, ver RED.md. */
    private static final Set<String> DEPENDIENTES_DE_OPERACION = Set.of("GEN_001", "VAL_007");
    private static final Set<String> TIPOS_TECNICOS = Set.of("SYSTEM_ERROR", "TECHNICAL_ERROR");
    /**
     * Decisiones vigentes del clasificador y de los enums de aplicacion en que el tipo del catalogo de la BD diverge: son fallos
     * tecnicos (500) aunque el catalogo diga BUSINESS/VALIDATION (CORR_001 y KPI_002 por configuracion; FES_003 y FES_009 con
     * {@code ErrorKind.TECHNICAL}). Se documentan en RED.md como duda; la prueba conserva la decision actual.
     */
    private static final Set<String> TECNICOS_POR_DECISION = Set.of("CORR_001", "KPI_002", "FES_003", "FES_009");
    /** AQR_006 (PIN repetido, reintento) figura TECHNICAL_ERROR en el catalogo pero se publica como 409 (ErrorKind.CONFLICT). */
    private static final Set<String> NEGOCIO_POR_DECISION = Set.of("AQR_006");

    private record Fila(String codigo, String tipo) {
    }

    private static List<Fila> inventario() {
        final List<Fila> filas = new ArrayList<>();
        try (InputStream in = DbFailureClassifierTd007Test.class.getResourceAsStream(RECURSO)) {
            if (in == null) {
                throw new IllegalStateException("Falta el recurso " + RECURSO);
            }
            for (final String linea : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                if (linea.isBlank() || linea.startsWith("#") || linea.startsWith("codigo;")) {
                    continue;
                }
                final String[] partes = linea.split(";");
                filas.add(new Fila(partes[0].strip(), partes[1].strip()));
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return filas;
    }

    static Stream<Arguments> codigosDeLaBd() {
        return inventario().stream()
                .filter(f -> !DEPENDIENTES_DE_OPERACION.contains(f.codigo()))
                .map(f -> Arguments.of(f.codigo(), f.tipo()));
    }

    private static String tecnico(final String codigo) {
        return "DBCODE=" + codigo + "|detalle tecnico mutable";
    }

    @Test
    void inventario_incluye_los_codigos_nuevos_de_P2_y_el_catch_all() {
        final Set<String> codigos = new java.util.HashSet<>();
        inventario().forEach(f -> codigos.add(f.codigo()));
        assertTrue(inventario().size() >= 240, "inventario demasiado corto: " + inventario().size());
        for (final String esperado : List.of("SEC_001", "SYS_001", "SES_032", "SES_033", "CAT_001", "CAT_002", "CAT_003",
                "CAT_004", "CAT_005", "CAT_006", "CAT_007", "CAT_008", "CAT_009")) {
            assertTrue(codigos.contains(esperado), "falta en el inventario: " + esperado);
        }
    }

    @ParameterizedTest(name = "{0} ({1}) no cae en ERR_DB_UNCLASSIFIED")
    @MethodSource("codigosDeLaBd")
    void todo_codigo_que_emite_la_bd_tiene_clasificacion_concreta(final String codigo, final String tipoCatalogo) {
        final ErrorDefinition definicion = DbFailureClassifier.classify(null, tecnico(codigo), null);

        assertNotEquals(DatabaseErrorCode.ERR_DB_UNCLASSIFIED.code(), definicion.code(),
                "El codigo " + codigo + " (" + tipoCatalogo + ") sigue sin clasificar");
    }

    @ParameterizedTest(name = "{0} ({1}) respeta el tipo del catalogo")
    @MethodSource("codigosDeLaBd")
    void el_tipo_de_la_clasificacion_respeta_el_tipo_del_catalogo(final String codigo, final String tipoCatalogo) {
        final ErrorDefinition definicion = DbFailureClassifier.classify(null, tecnico(codigo), null);

        final boolean esperadoTecnico = (TIPOS_TECNICOS.contains(tipoCatalogo) && !NEGOCIO_POR_DECISION.contains(codigo))
                || TECNICOS_POR_DECISION.contains(codigo);
        assertNotEquals(DatabaseErrorCode.ERR_DB_UNCLASSIFIED.code(), definicion.code(),
                "Sin clasificar: " + codigo);
        if (esperadoTecnico) {
            assertEquals(ErrorKind.TECHNICAL, definicion.kind(), codigo + " es tecnico en el catalogo (" + tipoCatalogo + ")");
        } else {
            assertNotEquals(ErrorKind.TECHNICAL, definicion.kind(), codigo + " es de negocio en el catalogo (" + tipoCatalogo + ")");
        }
    }

    /** GEN_001 y VAL_007 tienen semantica por SP; sin operacion conocida deben aun asi tener una clasificacion concreta. */
    @ParameterizedTest
    @MethodSource("codigosDependientesDeOperacion")
    void codigos_dependientes_de_operacion_no_caen_en_unclassified_sin_operacion(final String codigo) {
        assertNotEquals(DatabaseErrorCode.ERR_DB_UNCLASSIFIED.code(),
                DbFailureClassifier.classify(null, tecnico(codigo), null).code());
    }

    static Stream<String> codigosDependientesDeOperacion() {
        return DEPENDIENTES_DE_OPERACION.stream().sorted();
    }

    @Test
    void sys_001_con_detalle_de_error_nativo_es_error_tecnico_de_sistema() {
        final String mensaje = "DBCODE=SYS_001|[CORRELATION_ID=3f2a][ERROR_NUMBER=515][ERROR_MESSAGE=Cannot insert NULL]";

        final ErrorDefinition definicion = DbFailureClassifier.classify("El usuario no existe", mensaje, "crearUsuario");

        assertNotEquals(DatabaseErrorCode.ERR_DB_UNCLASSIFIED.code(), definicion.code(), "SYS_001 debe tener su propia clasificacion");
        assertEquals(ErrorKind.TECHNICAL, definicion.kind());
    }

    @Test
    void sys_001_no_depende_del_texto_del_mensaje_de_usuario_ni_del_marcador_correlation_id() {
        final ErrorDefinition conTextoDeNegocio = DbFailureClassifier.classify(
                "El estudiante esta inactivo y el grupo no existe", "DBCODE=SYS_001|[CORRELATION_ID=1][MESSAGE=x]", null);
        final ErrorDefinition sinCorrelacion = DbFailureClassifier.classify(null, "DBCODE=SYS_001|detalle sin marcador", null);

        assertEquals(ErrorKind.TECHNICAL, conTextoDeNegocio.kind());
        assertEquals(sinCorrelacion.code(), conTextoDeNegocio.code());
        assertNotEquals(DatabaseErrorCode.ERR_DB_UNCLASSIFIED.code(), sinCorrelacion.code());
    }

    @Test
    void el_respaldo_heuristico_por_texto_ya_no_existe() {
        final List<String> metodos = Arrays.stream(DbFailureClassifier.class.getDeclaredMethods())
                .map(Method::getName)
                .toList();

        for (final String retirado : List.of("classifyLegacy", "normalize", "contains", "containsAny", "doesNotExist", "isScheduleConflict")) {
            assertTrue(!metodos.contains(retirado), "El respaldo heuristico sigue presente: " + retirado + " en " + metodos);
        }
    }

    @ParameterizedTest(name = "sin DBCODE, \"{0}\" ya no se adivina por texto")
    @MethodSource("mensajesViejosSinCodigo")
    void un_mensaje_sin_dbcode_no_se_clasifica_por_su_texto(final String mensajeUsuario, final String mensajeTecnico) {
        assertEquals(DatabaseErrorCode.ERR_DB_UNCLASSIFIED.code(),
                DbFailureClassifier.classify(mensajeUsuario, mensajeTecnico, "registrarEstudianteEnGrupo").code());
    }

    static Stream<Arguments> mensajesViejosSinCodigo() {
        return Stream.of(
                Arguments.of("El estudiante no existe", "Estudiante no encontrado"),
                Arguments.of("El grupo ya no tiene cupos disponibles", "cupo superado"),
                Arguments.of("El correo ya se encuentra registrado", "correo duplicado"),
                Arguments.of("Cruce de horario del docente", "conflicto de horario"),
                Arguments.of("El usuario esta inactivo", "usuario inactivo")
        );
    }

    @Test
    void el_dbcode_se_reconoce_aunque_el_mensaje_tecnico_traiga_prefijo() {
        assertEquals(CatalogoErrorCode.ASI_006,
                DbFailureClassifier.classify(null, "[CORRELATION_ID=abc] DBCODE=ASI_006|detalle", null));
        assertEquals(CatalogoErrorCode.ASI_006,
                DbFailureClassifier.classify(null, "com.microsoft.sqlserver.jdbc.SQLServerException: DBCODE=ASI_006|detalle", null));
    }

    @Test
    void dbTechnicalError_extrae_codigo_y_detalle_con_prefijo() {
        final Optional<DbTechnicalError> parsed = DbTechnicalError.parse("prefijo previo DBCODE=SES_033|detalle");

        assertTrue(parsed.isPresent(), "el formato viejo podia llevar prefijos");
        assertEquals("SES_033", parsed.orElseThrow().codigo());
        assertEquals("detalle", parsed.orElseThrow().detalle());
    }

    @Test
    void dbCodeOf_extrae_el_codigo_con_prefijo() {
        assertEquals(Optional.of("CAT_004"), DbExceptionTranslator.dbCodeOf("ruido DBCODE=CAT_004|x"));
    }
}
