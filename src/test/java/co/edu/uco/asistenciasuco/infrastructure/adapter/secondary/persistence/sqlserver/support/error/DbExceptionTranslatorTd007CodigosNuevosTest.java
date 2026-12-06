package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.error;

import co.edu.uco.asistenciasuco.application.exception.business.ConflictException;
import co.edu.uco.asistenciasuco.application.exception.internal.InternalApplicationException;
import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import co.edu.uco.asistenciasuco.crosscutting.exception.catalog.CommonErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** TD-007 (GREEN): los codigos nuevos de la BD (P1/P2) llegan a su HTTP con su propio codigo publico. */
class DbExceptionTranslatorTd007CodigosNuevosTest {

    private static void fallo(final String dbCode) {
        DbExceptionTranslator.throwIfFailed(false, "irrelevante", "DBCODE=" + dbCode + "|detalle", "corr", "operacionPrueba");
    }

    @ParameterizedTest
    @CsvSource({"ARC_007", "SES_032"})
    void arc_007_y_ses_032_son_conflicto_con_su_codigo(final String codigo) {
        final ConflictException exception = assertThrows(ConflictException.class, () -> fallo(codigo));

        assertEquals(codigo, exception.getCode());
    }

    @Test
    void ses_033_es_validacion_con_su_codigo() {
        final ValidationException exception = assertThrows(ValidationException.class, () -> fallo("SES_033"));

        assertEquals("SES_033", exception.getCode());
    }

    @ParameterizedTest
    @CsvSource({"CAT_002", "CAT_009", "ALR_002", "ERR_CAPACIDAD_GRUPO_INVALIDA", "SYS_001"})
    void los_fallos_tecnicos_conocidos_siguen_siendo_500_con_mensaje_seguro(final String codigo) {
        final DatabaseOperationException exception = assertThrows(DatabaseOperationException.class, () -> fallo(codigo));

        assertEquals(exception.getErrorDefinition().orElseThrow().defaultMessage(), exception.getMessage());
    }

    @Test
    void la_fabrica_tecnica_solo_acepta_definiciones_tecnicas() {
        assertThrows(IllegalArgumentException.class, () -> InternalApplicationException.tecnico(CommonErrorCode.CONFLICT, null));
        assertThrows(NullPointerException.class, () -> InternalApplicationException.tecnico(null, null));
    }
}
