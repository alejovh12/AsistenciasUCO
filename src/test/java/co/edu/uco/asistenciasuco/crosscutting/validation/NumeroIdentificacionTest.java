package co.edu.uco.asistenciasuco.crosscutting.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** TD-006: numero de identificacion como texto, de 4 a 20 letras o digitos sin espacios. */
class NumeroIdentificacionTest {

    @ParameterizedTest
    @ValueSource(strings = {"1234", "00123456", "1017334455", "ab123456", "AB123456", " 123456 ", "12345678901234567890", "X1Y2"})
    void acepta_cedulas_con_ceros_pasaportes_y_los_limites(final String valor) {
        assertTrue(NumeroIdentificacion.esValido(valor));
    }

    @ParameterizedTest
    @ValueSource(strings = {"123", "123456789012345678901", "12 34", "12-34", "12.5", "ñandú123", "Ábc123", "ßßßß", "12\t34", "<b>1234"})
    void rechaza_longitudes_fuera_de_rango_espacios_simbolos_y_acentos(final String valor) {
        assertFalse(NumeroIdentificacion.esValido(valor));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void nulo_o_vacio_no_es_valido_y_no_se_normaliza(final String valor) {
        assertFalse(NumeroIdentificacion.esValido(valor));
        assertNull(NumeroIdentificacion.normalizar(valor));
    }

    @Test
    void normaliza_con_trim_y_mayusculas_conservando_los_ceros() {
        assertEquals("AB123456", NumeroIdentificacion.normalizar(" ab123456 "));
        assertEquals("00123456", NumeroIdentificacion.normalizar("00123456"));
    }
}
