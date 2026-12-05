package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository;

import co.edu.uco.asistenciasuco.application.exception.ApplicationException;
import co.edu.uco.asistenciasuco.application.exception.business.ConflictException;
import co.edu.uco.asistenciasuco.application.exception.business.ResourceNotFoundException;
import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import co.edu.uco.asistenciasuco.crosscutting.exception.ErrorDefinition;
import co.edu.uco.asistenciasuco.crosscutting.exception.ErrorKind;
import jakarta.persistence.PersistenceException;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * TD-007 (DEUDA-001 P3b), fase RED. Los SP de lectura relanzan el error nativo de SQL Server con su numero intacto
 * ({@code SQLException.getErrorCode()}); el backend lo clasifica por numero, no por texto. Tabla esperada en RED.md.
 */
class DbCodeTranslatorNativoTd007Test {

    private static PersistenceException nativo(final int numero, final String mensaje) {
        return new PersistenceException("could not execute query", new SQLException(mensaje, "S0001", numero));
    }

    @ParameterizedTest(name = "error nativo {0} (duplicado) -> 409")
    @ValueSource(ints = {2627, 2601})
    void clave_duplicada_es_conflicto(final int numero) {
        final RuntimeException traducida = DbCodeTranslator.traducir(nativo(numero, "Violation of UNIQUE KEY constraint"));

        assertInstanceOf(ConflictException.class, traducida);
    }

    @Test
    void violacion_de_llave_foranea_es_conflicto() {
        final RuntimeException traducida = DbCodeTranslator.traducir(
                nativo(547, "The DELETE statement conflicted with the REFERENCE constraint"));

        assertInstanceOf(ConflictException.class, traducida);
    }

    @Test
    void el_numero_nativo_se_lee_aunque_este_varios_niveles_abajo() {
        final SQLException sql = new SQLException("Violation of PRIMARY KEY constraint", "23000", 2627);
        final PersistenceException envuelta = new PersistenceException("x", new ConstraintViolationException("y", sql, "PK_Z"));

        assertInstanceOf(ConflictException.class, DbCodeTranslator.traducir(envuelta));
    }

    @Test
    void deadlock_es_servicio_no_disponible_reintentable() {
        final RuntimeException traducida = DbCodeTranslator.traducir(
                nativo(1205, "Transaction was deadlocked on lock resources and has been chosen as the deadlock victim"));

        final ApplicationException aplicacion = assertInstanceOf(ApplicationException.class, traducida);
        assertEquals(ErrorKind.SERVICE_UNAVAILABLE, aplicacion.getErrorDefinition().orElseThrow().kind());
    }

    @Test
    void zona_horaria_invalida_es_fallo_tecnico_de_configuracion_clasificado() {
        final RuntimeException traducida = DbCodeTranslator.traducir(
                nativo(9820, "The time zone parameter 'X' provided to function 'timezone' is invalid."));

        final ApplicationException aplicacion = assertInstanceOf(ApplicationException.class, traducida);
        final ErrorDefinition definicion = aplicacion.getErrorDefinition().orElseThrow();
        assertEquals(ErrorKind.TECHNICAL, definicion.kind());
        assertNotEquals("ERR_DB_UNCLASSIFIED", definicion.code());
    }

    @Test
    void truncamiento_de_cadena_es_validacion() {
        final RuntimeException traducida = DbCodeTranslator.traducir(
                nativo(8152, "String or binary data would be truncated"));

        assertInstanceOf(ValidationException.class, traducida);
    }

    // --- Guardas que ya se cumplen hoy y no deben romperse al implementar. ---

    @Test
    void guarda_un_dbcode_en_el_mensaje_manda_sobre_el_numero_nativo() {
        final PersistenceException exception = nativo(2627, "DBCODE=ASI_004|no existe");

        assertInstanceOf(ResourceNotFoundException.class, DbCodeTranslator.traducir(exception));
    }

    @Test
    void guarda_un_numero_nativo_desconocido_sigue_siendo_fallo_tecnico() {
        final PersistenceException exception = nativo(99999, "error raro");

        assertSame(exception, DbCodeTranslator.traducir(exception));
    }
}
