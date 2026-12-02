package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.error;

import co.edu.uco.asistenciasuco.application.exception.catalog.MensajeUsuarioErrorCode;
import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * E2E H-31 (migracion 87 de la BD): {@code usp_registrar_o_actualizar_plan_estudio} rechaza un INP que no es YYYY ni YYYYP o cuyo anio
 * queda fuera del rango con {@code PLA_007}. Llega al cliente como 400 con su propio codigo y el texto que resolvio la base de datos
 * (lleva el anio minimo y el maximo vigentes), no como error tecnico.
 */
class DbExceptionTranslatorPlanInpTest {

    private static final String MENSAJE_DB =
            "El INP del plan debe ser un año (por ejemplo 2027) o un año con su periodo (por ejemplo 20271), entre 1990 y 2031.";

    @Test
    void PLA_007_es_validacion_con_su_codigo_y_conserva_el_mensaje_de_la_base_de_datos() {
        final ValidationException exception = assertThrows(ValidationException.class, () -> DbExceptionTranslator.throwIfFailed(
                false, MENSAJE_DB, "DBCODE=PLA_007|detalle tecnico", "corr", "registrarOActualizarPlanEstudio"));

        assertEquals("PLA_007", exception.getCode());
        assertEquals(MENSAJE_DB, exception.getMessage());
    }

    @Test
    void PLA_007_se_clasifica_con_el_codigo_del_catalogo_de_mensajes_de_usuario() {
        assertEquals(MensajeUsuarioErrorCode.PLA_007,
                DbFailureClassifier.classify(MENSAJE_DB, "DBCODE=PLA_007|detalle tecnico", "registrarOActualizarPlanEstudio"));
    }
}
