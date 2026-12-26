package co.edu.uco.asistenciasuco.application.features.alertainasistencia.common;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** PB-06: el grupo no repite la asignatura y los porcentajes se escriben como en pantalla (es-CO). */
class TextoAvisoTest {

    @ParameterizedTest
    @CsvSource({
            "G01, Bases, G01 de Bases",
            "Grupo 02 - Matemáticas Financieras, Matemáticas Financieras, Grupo 02 - Matemáticas Financieras",
            "Grupo 02 - MATEMÁTICAS FINANCIERAS, Matemáticas Financieras, Grupo 02 - MATEMÁTICAS FINANCIERAS",
            "G01, '', G01",
            "G01, , G01"
    })
    void noRepiteLaAsignatura(final String grupo, final String asignatura, final String esperado) {
        assertEquals(esperado, TextoAviso.grupoConAsignatura(grupo, asignatura));
    }

    @Test
    void grupoAusenteNoEscribeNull() {
        assertEquals("Bases", TextoAviso.grupoConAsignatura(null, "Bases"));
        assertEquals("", TextoAviso.grupoConAsignatura(null, null));
    }

    @ParameterizedTest
    @CsvSource({"18.18, '18,18'", "16.50, '16,5'", "20.00, 20", "100, 100", "0.00, 0"})
    void porcentajeConComaYSinCerosSobrantes(final BigDecimal valor, final String esperado) {
        assertEquals(esperado, TextoAviso.porcentaje(valor));
    }

    @Test
    void porcentajeAusenteQuedaVacio() {
        assertEquals("", TextoAviso.porcentaje(null));
    }
}
