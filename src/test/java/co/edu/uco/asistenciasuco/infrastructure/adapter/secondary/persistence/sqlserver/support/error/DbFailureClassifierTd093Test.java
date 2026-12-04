package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.error;

import co.edu.uco.asistenciasuco.application.exception.business.ConflictException;
import co.edu.uco.asistenciasuco.application.features.admin.exception.AdmisionEstudianteErrorCode;
import co.edu.uco.asistenciasuco.application.features.admin.exception.DecanoErrorCode;
import co.edu.uco.asistenciasuco.application.features.decano.exception.CoordinadorErrorCode;
import co.edu.uco.asistenciasuco.crosscutting.exception.ErrorDefinition;
import co.edu.uco.asistenciasuco.crosscutting.exception.ErrorKind;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * TD-093 (BD migracion 96): el alta de decano o coordinador de una persona que ya tiene el rol responde 409 con su codigo de
 * catalogo (DEC_021 decano inactivo, COO_004 coordinador activo, COO_005 coordinador inactivo), y el documento y el correo de
 * personas distintas responden ADS_004 (409), igual que en la admision de estudiantes.
 */
class DbFailureClassifierTd093Test {

    private static final String USER = "Mensaje publico.";

    private static String tecnico(final String codigo) {
        return "DBCODE=" + codigo + "|detalle tecnico mutable";
    }

    static Stream<Arguments> codigos() {
        return Stream.of(
                Arguments.of("DEC_021", "crearDecano", DecanoErrorCode.DEC_021),
                Arguments.of("COO_004", "crearCoordinador", CoordinadorErrorCode.COO_004),
                Arguments.of("COO_005", "crearCoordinador", CoordinadorErrorCode.COO_005),
                Arguments.of("ADS_004", "crearDecano", AdmisionEstudianteErrorCode.ADS_004),
                Arguments.of("ADS_004", "crearCoordinador", AdmisionEstudianteErrorCode.ADS_004)
        );
    }

    @ParameterizedTest
    @MethodSource("codigos")
    void el_rechazo_es_conflicto_con_su_codigo_de_catalogo(final String codigo, final String operacion, final ErrorDefinition esperado) {
        final ErrorDefinition clasificado = DbFailureClassifier.classify(USER, tecnico(codigo), operacion);

        assertEquals(esperado, clasificado);
        assertEquals(codigo, clasificado.code());
        assertEquals(ErrorKind.CONFLICT, clasificado.kind());
        final String detalle = tecnico(codigo);
        final ConflictException conflicto = assertThrows(ConflictException.class,
                () -> DbExceptionTranslator.throwIfFailed(false, USER, detalle, "c", operacion));
        assertEquals(codigo, conflicto.getCode());
    }
}
