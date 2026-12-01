package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.sesion.v2;

import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.response.CancelacionSesionResponse;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.UUID;

/**
 * Wire de {@code SesionV2} (UTC-D07). {@code fechaHoraInicio}/{@code fechaHoraFin} son instantes UTC
 * con sufijo {@code Z} solo si {@code estadoTemporal = CONFIRMADA}; en una sesion INDETERMINADA se
 * serializan explicitamente como {@code null} junto con {@code procedenciaTemporal}.
 * CULM-001 B.1 (§3.2.4): {@code estado} ({@code PROGRAMADA | CANCELADA}) y {@code cancelacion} ({@code null} si esta
 * programada). DEC-065 (2): {@code estadoSolicitud} ({@code PENDIENTE|APROBADA|RECHAZADA}, {@code null} si no nacio como
 * solicitud) y {@code pendienteAprobacion}. E2E H-46: {@code tieneAsistencia} = la sesion ya tiene asistencia o toma registrada y la
 * base de datos no permite cancelarla (regla de {@code usp_cancelar_sesion}); la interfaz no ofrece "Cancelar sesion".
 */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record SesionV2Response(
        UUID sesion,
        UUID grupo,
        String nombre,
        Integer numero,
        String codigo,
        Integer numeroSemana,
        String codigoGrupo,
        String nombreGrupo,
        String fechaHoraInicio,
        String fechaHoraFin,
        String estadoTemporal,
        String procedenciaTemporal,
        String estado,
        CancelacionSesionResponse cancelacion,
        String estadoSolicitud,
        boolean pendienteAprobacion,
        boolean tieneAsistencia
) {
}
