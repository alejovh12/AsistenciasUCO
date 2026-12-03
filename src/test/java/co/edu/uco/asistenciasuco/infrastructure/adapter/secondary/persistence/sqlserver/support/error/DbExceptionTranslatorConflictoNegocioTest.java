package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.error;

import co.edu.uco.asistenciasuco.application.exception.business.ConflictException;
import co.edu.uco.asistenciasuco.application.exception.catalog.MensajeUsuarioErrorCode;
import co.edu.uco.asistenciasuco.crosscutting.exception.catalog.CommonErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * H-29 (E2E 2026-11-30): los conflictos 409 de negocio (periodo con grupos, nombre o codigo repetido, semestre con asignaturas,
 * plan duplicado, programa) entregaban el texto generico de CONFLICT. Cada DBCODE de negocio entrega ahora el mensaje
 * institucional que resolvio la BD; el codigo publico sigue siendo CONFLICT.
 */
@DisplayName("H-29 - conflictos de negocio con el mensaje del catalogo")
class DbExceptionTranslatorConflictoNegocioTest {

    private static final String MENSAJE_BD = "Mensaje institucional resuelto por la BD.";

    @ParameterizedTest
    @ValueSource(strings = {"ASI_002", "ASI_003", "ASI_005", "PER_003", "PER_004", "PLA_003", "PLA_005", "PLA_006",
            "GEN_003", "PROG_002", "PROG_003", "PROG_005", "PROG_007", "PROG_008"})
    void el_conflicto_de_negocio_conserva_el_mensaje_de_la_bd(final String dbCode) {
        final ConflictException exception = assertThrows(ConflictException.class, () -> DbExceptionTranslator.throwIfFailed(
                false, MENSAJE_BD, "DBCODE=" + dbCode + "|detalle", "corr", "operacion"));

        assertEquals(MENSAJE_BD, exception.getMessage());
        assertEquals("CONFLICT", exception.getCode());
    }

    /**
     * Los tres conflictos que el E2E 2026-12-02 aun no habia probado, con la operacion real del adaptador y el texto literal de la
     * semilla de mensajes de la BD (con sus tildes): el usuario recibe el mensaje de negocio, no el generico del 409.
     */
    @ParameterizedTest(name = "{0} {1}")
    @CsvSource(delimiter = '|', value = {
            "eliminarPeriodoAcademico|PER_004|El período académico tiene grupos o sesiones asociados y no se puede eliminar.",
            "crearAsignatura|ASI_002|Ya existe una asignatura con ese código. Usa \"Asociar asignatura existente\" para agregarla a este plan.",
            "actualizarAsignatura|ASI_002|Ya existe una asignatura con ese código. Usa \"Asociar asignatura existente\" para agregarla a este plan.",
            "quitarSemestrePlanEstudio|PLA_006|El semestre tiene asignaturas asociadas. Reubíquelas o elimínelas primero."
    })
    void H29_los_conflictos_de_periodo_asignatura_y_semestre_dicen_su_motivo(
            final String operacion, final String dbCode, final String mensajeDeLaBd) {
        final ConflictException exception = assertThrows(ConflictException.class, () -> DbExceptionTranslator.throwIfFailed(
                false, mensajeDeLaBd, "DBCODE=" + dbCode + "|Regla de negocio. Correlacion: 7f1c", "corr", operacion));

        assertEquals(mensajeDeLaBd, exception.getMessage());
        assertEquals("CONFLICT", exception.getCode());
        assertTrue(!exception.getMessage().equals(CommonErrorCode.CONFLICT.defaultMessage()));
    }

    @Test
    void sin_mensaje_de_la_bd_usa_el_respaldo_del_codigo() {
        final ConflictException exception = assertThrows(ConflictException.class, () -> DbExceptionTranslator.throwIfFailed(
                false, " ", "DBCODE=PER_004|detalle", "corr", "operacion"));

        assertEquals(CommonErrorCode.CONFLICT.defaultMessage(), exception.getMessage());
    }

    @Test
    void un_conflicto_sin_mensaje_propio_en_catalogo_no_se_reemplaza() {
        // VAL_006 es el correo duplicado del catalogo: no se muestra en conflictos de otro dominio.
        final ConflictException exception = assertThrows(ConflictException.class, () -> DbExceptionTranslator.throwIfFailed(
                false, MENSAJE_BD, "DBCODE=VAL_006|detalle", "corr", "operacion"));

        assertEquals(CommonErrorCode.CONFLICT.defaultMessage(), exception.getMessage());
    }

    @Test
    void el_texto_generico_del_conflicto_lleva_tildes() {
        assertEquals("La operación genera un conflicto con el estado actual.", CommonErrorCode.CONFLICT.defaultMessage());
        assertEquals("No fue posible completar la operación solicitada.", CommonErrorCode.BUSINESS_ERROR.defaultMessage());
    }

    @Test
    void el_codigo_de_grupo_repetido_tiene_codigo_y_mensaje_propios() {
        final ConflictException exception = assertThrows(ConflictException.class, () -> DbExceptionTranslator.throwIfFailed(
                false, MENSAJE_BD, "DBCODE=GRUP_004|detalle", "corr", "crearGrupo"));

        assertEquals("GRUP_004", exception.getCode());
        assertEquals(MensajeUsuarioErrorCode.GRUP_004.defaultMessage(), exception.getMessage());
    }
}
