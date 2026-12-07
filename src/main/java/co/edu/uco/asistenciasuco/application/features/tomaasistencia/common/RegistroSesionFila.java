package co.edu.uco.asistenciasuco.application.features.tomaasistencia.common;

import java.util.UUID;

/**
 * PAG-SERVIDOR lote 6: matricula activa del grupo con su ultimo registro de asistencia en la sesion
 * ({@code usp_consultar_registros_sesion_paginado}); {@code estado} nulo sin registro.
 */
public record RegistroSesionFila(UUID estudianteId, String documento, String nombreCompleto, String estado) {
}
