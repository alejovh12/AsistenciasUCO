package co.edu.uco.asistenciasuco.application.features.tomaasistencia.common;

import java.time.Instant;
import java.util.UUID;

/**
 * PAG-SERVIDOR lote 6: fila de la toma filtrada en la base de datos ({@code usp_consultar_asistencias_toma_filtrada_paginado}).
 * {@code estado} nulo si el estudiante aun no tiene registro; {@code esFaltante} sin registro o con SJC (pendiente de validar);
 * {@code fueMarcadoAlCerrar} SJC que inserto el cierre de la toma.
 */
public record AsistenciaTomaFiltradaFila(
        UUID estudianteId,
        String nombreCompleto,
        String estado,
        boolean registradoPorEstudiante,
        Instant fechaRegistroUtc,
        boolean esFaltante,
        boolean fueMarcadoAlCerrar
) {
}
