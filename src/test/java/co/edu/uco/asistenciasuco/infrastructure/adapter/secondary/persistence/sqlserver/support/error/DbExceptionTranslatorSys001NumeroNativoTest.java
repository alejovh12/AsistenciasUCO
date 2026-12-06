package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.error;

import co.edu.uco.asistenciasuco.application.exception.ApplicationException;
import co.edu.uco.asistenciasuco.application.exception.business.ConflictException;
import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import co.edu.uco.asistenciasuco.crosscutting.exception.ErrorKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * TD-007: los errores nativos de los SP de comando llegan como {@code DBCODE=SYS_001|[CORRELATION_ID=..][ORIGEN=BASE_DATOS][TYPE=ERROR]
 * [NUMBER=<n>]...} (ufn_obtener_detalle_error). El campo NUMBER es estructurado (no heuristica de texto) y usa la misma tabla de errores
 * nativos que los SP de lectura.
 */
class DbExceptionTranslatorSys001NumeroNativoTest {

    private static String detalle(final String numero, final String mensaje) {
        return "DBCODE=SYS_001|[CORRELATION_ID=3F2A][ORIGEN=BASE_DATOS][TYPE=ERROR][NUMBER=" + numero
                + "][SEVERITY=14][STATE=1][PROCEDURE=usp_x][LINE=10][MESSAGE=" + mensaje + "]";
    }

    private static void fallo(final String tecnico) {
        DbExceptionTranslator.throwIfFailed(false, "irrelevante", tecnico, "corr", "operacionPrueba");
    }

    @ParameterizedTest
    @ValueSource(strings = {"2627", "2601", "547"})
    void clave_duplicada_o_llave_foranea_es_conflicto(final String numero) {
        assertInstanceOf(ConflictException.class, assertThrows(ApplicationException.class, () -> fallo(detalle(numero, "x"))));
    }

    @Test
    void deadlock_es_servicio_no_disponible() {
        final ApplicationException e = assertThrows(ApplicationException.class, () -> fallo(detalle("1205", "deadlock")));

        assertEquals(ErrorKind.SERVICE_UNAVAILABLE, e.getErrorDefinition().orElseThrow().kind());
        assertEquals("ERR_BD_NO_DISPONIBLE", e.getCode());
    }

    @Test
    void truncamiento_es_validacion() {
        assertInstanceOf(ValidationException.class, assertThrows(ApplicationException.class, () -> fallo(detalle("8152", "truncado"))));
    }

    @Test
    void zona_horaria_invalida_es_tecnico_con_codigo_propio() {
        final ApplicationException e = assertThrows(ApplicationException.class, () -> fallo(detalle("9820", "tz")));

        assertEquals(ErrorKind.TECHNICAL, e.getErrorDefinition().orElseThrow().kind());
        assertNotEquals("ERR_DB_UNCLASSIFIED", e.getCode());
        assertNotEquals("ERR_DB_SYSTEM_ERROR", e.getCode());
    }

    @ParameterizedTest
    @ValueSource(strings = {"515", "99999"})
    void numero_desconocido_sigue_siendo_error_de_sistema(final String numero) {
        final DatabaseOperationException e = assertThrows(DatabaseOperationException.class, () -> fallo(detalle(numero, "x")));

        assertEquals("ERR_DB_SYSTEM_ERROR", e.getCode());
    }

    @Test
    void sin_campo_number_es_error_de_sistema() {
        final DatabaseOperationException e = assertThrows(DatabaseOperationException.class,
                () -> fallo("DBCODE=SYS_001|[CORRELATION_ID=1][MESSAGE=algo]"));

        assertEquals("ERR_DB_SYSTEM_ERROR", e.getCode());
    }

    @Test
    void un_number_dentro_del_mensaje_no_cuenta_solo_el_campo_estructurado() {
        final DatabaseOperationException e = assertThrows(DatabaseOperationException.class,
                () -> fallo("DBCODE=SYS_001|[CORRELATION_ID=1][MESSAGE=texto [NUMBER=2627] libre]"));

        assertEquals("ERR_DB_SYSTEM_ERROR", e.getCode());
    }

    @Test
    void number_en_un_codigo_que_no_es_sys_001_se_ignora() {
        final DatabaseOperationException e = assertThrows(DatabaseOperationException.class,
                () -> fallo("DBCODE=NUEVO_999|[CORRELATION_ID=1][NUMBER=2627]"));

        assertEquals("ERR_DB_UNCLASSIFIED", e.getCode());
    }
}
