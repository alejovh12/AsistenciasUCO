package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * CULM-001 C.1 (contrato 3.2): revision de cancelacion por inasistencia para las bandejas del docente, del coordinador y del decano.
 * TD-118: {@code esResolutorActual} solo se publica al coordinador y al decano; en la bandeja del docente va null y se omite
 * (el docente nunca resuelve, DEC-065). N-13: {@code numeroIdentificacionEstudiante} alimenta la columna Documento de las bandejas.
 */
public record RevisionCancelacionResponse(
        UUID id,
        String estado,
        String nombreEstado,
        boolean requiereAccionDocente,
        boolean requiereAccionResolutor,
        @JsonInclude(JsonInclude.Include.NON_NULL) Boolean esResolutorActual,
        List<String> accionesPermitidas,
        String perfilResolutorActual,
        Instant fechaEscalamientoUtc,
        Persona estudiante,
        String estadoMatricula,
        Referencia grupo,
        Referencia asignatura,
        Persona docente,
        Programa programa,
        BigDecimal porcentajeCreacion,
        BigDecimal porcentajeActual,
        BigDecimal umbralPerdida,
        BigDecimal horasFalta,
        BigDecimal horasDictadas,
        Instant fechaCreacionUtc,
        String decisionDocente,
        String motivoDocente,
        Instant fechaDecisionDocenteUtc,
        String decisionResolucion,
        String motivoResolucion,
        Resolutor resolutor,
        Instant fechaResolucionUtc,
        String codigoPermanenciaActual,
        String numeroIdentificacionEstudiante
) {

    public record Persona(UUID id, String nombreCompleto) {
    }

    public record Referencia(UUID id, Integer codigo, String nombre) {
    }

    public record Programa(UUID id, String nombre) {
    }

    public record Resolutor(String nombreCompleto, String perfil) {
    }
}
