package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository;

import co.edu.uco.asistenciasuco.application.secondaryports.repository.ResumenAsistenciaQueryPort.FilaResumen;
import jakarta.persistence.Tuple;
import jakarta.persistence.TupleElement;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * E2E H-16 (migracion 88 de la BD): los resumenes de asistencia agregan al final la columna {@code horasPeriodo}, la base del porcentaje
 * de inasistencia. El mapeo la lee si el SP la entrega y la deja nula si la BD es anterior a la 88 (un {@link Tuple} real lanza
 * {@code IllegalArgumentException} ante un alias ausente).
 */
class ResumenAsistenciaHorasPeriodoMapeoTest {

    private static Tuple fila(final boolean conHorasPeriodo) {
        final Map<String, Object> valores = new HashMap<>();
        valores.put("idGrupo", UUID.randomUUID());
        valores.put("idEstudiante", UUID.randomUUID());
        valores.put("codigoEstadoEstudiante", "INSCRITA");
        valores.put("sesionesEjecutadas", 8);
        valores.put("horasDictadas", new BigDecimal("62.00"));
        valores.put("horasAsistidas", new BigDecimal("60.00"));
        valores.put("horasFalta", new BigDecimal("2.00"));
        valores.put("horasExcusa", new BigDecimal("0.00"));
        valores.put("horasSinRegistro", new BigDecimal("0.00"));
        valores.put("porcentajeInasistencia", new BigDecimal("2.86"));
        valores.put("porcentajeAsistenciaHoras", new BigDecimal("96.77"));
        valores.put("codigoPermanencia", "AL_DIA");
        valores.put("umbralAdvertencia", new BigDecimal("15.00"));
        valores.put("umbralPerdida", new BigDecimal("20.00"));
        if (conHorasPeriodo) {
            valores.put("horasPeriodo", new BigDecimal("70.00"));
        }
        final Tuple tuple = mock(Tuple.class);
        when(tuple.get(anyString())).thenAnswer(invocacion -> valores.get(invocacion.<String>getArgument(0)));
        final List<TupleElement<?>> elementos = valores.keySet().stream().map(alias -> {
            final TupleElement<?> elemento = mock(TupleElement.class);
            when(elemento.getAlias()).thenReturn(alias);
            return elemento;
        }).collect(java.util.stream.Collectors.toList());
        when(tuple.getElements()).thenReturn(elementos);
        return tuple;
    }

    @Test
    void H16_el_mapeo_lee_horasPeriodo_cuando_el_sp_la_entrega() {
        final FilaResumen resumen = ResumenAsistenciaJpaRepository.aFila(fila(true), "Ana Perez", null);

        assertEquals(new BigDecimal("70.00"), resumen.indicadores().horasPeriodo());
        assertEquals(new BigDecimal("62.00"), resumen.indicadores().horasDictadas(), "las horas dictadas conservan su significado");
    }

    @Test
    void H16_con_una_bd_anterior_a_la_88_horasPeriodo_queda_nula_sin_fallar() {
        final FilaResumen resumen = ResumenAsistenciaJpaRepository.aFila(fila(false), "Ana Perez", null);

        assertNull(resumen.indicadores().horasPeriodo());
        assertEquals(new BigDecimal("2.00"), resumen.indicadores().horasFalta());
    }
}
