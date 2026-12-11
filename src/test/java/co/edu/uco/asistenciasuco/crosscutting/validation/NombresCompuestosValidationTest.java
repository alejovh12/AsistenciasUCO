package co.edu.uco.asistenciasuco.crosscutting.validation;

import co.edu.uco.asistenciasuco.application.features.usuario.domain.rules.NombrePersonaRule;
import co.edu.uco.asistenciasuco.application.features.usuario.exception.UsuarioErrorCode;
import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * E2E A2 (F-08 / V2B-073): los nombres con guion y apostrofo ({@code María-José}, {@code O'Neil}) los acepta el servidor en todas
 * las capas que comparten {@link ValidationHelper}: validadores de request, la anotacion {@code @NombrePersona} y la regla de
 * dominio. La otra capa que los rechazaba era {@code ufn_validar_texto} de la base (migracion 121; prueba T-SQL
 * {@code test_e2e_a2_defectos.sql}, que los pasa por {@code usp_sincronizar_usuario_interno}).
 */
class NombresCompuestosValidationTest {

    @ParameterizedTest
    @ValueSource(strings = {"María-José", "O'Neil", "O’Neil", "Ruiz-Pérez", "De la Cruz-Peña", "Ñuñez", "D'Artagnan-Pérez", "  María   José  "})
    void acepta_nombres_con_guion_apostrofo_y_eñes(final String nombre) {
        assertTrue(ValidationHelper.isValidPersonName(nombre), nombre);
        assertEquals(nombre, NombrePersonaRule.validarObligatorio(nombre, UsuarioErrorCode.ERR_NOMBRE_PERSONA_INVALIDO));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-Ana", "Ana-", "'Ana", "Ana'", "Ana--Luz", "Ana''Luz", "Ana - Luz", "Ana$", "Ana1", "<b>Ana</b>"})
    void rechaza_separadores_colgados_repetidos_y_caracteres_invalidos(final String nombre) {
        assertFalse(ValidationHelper.isValidPersonName(nombre), nombre);
        final ValidationException error = assertThrows(ValidationException.class,
                () -> NombrePersonaRule.validarObligatorio(nombre, UsuarioErrorCode.ERR_NOMBRE_PERSONA_INVALIDO));
        assertEquals("ERR_NOMBRE_PERSONA_INVALIDO", error.getCode());
    }

    @Test
    void el_opcional_vacio_es_valido_y_el_compuesto_tambien() {
        assertEquals("", NombrePersonaRule.validarOpcional("  "));
        assertEquals("O'Neil", NombrePersonaRule.validarOpcional("O'Neil"));
    }
}
