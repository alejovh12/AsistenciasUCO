package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.audit;

import co.edu.uco.asistenciasuco.application.secondaryports.audit.SincronizacionExternaAuditPort;
import co.edu.uco.asistenciasuco.crosscutting.sanitization.SensitiveDataSanitizer;
import co.edu.uco.asistenciasuco.infrastructure.audit.contract.AuditEventPublisher;
import co.edu.uco.asistenciasuco.infrastructure.audit.model.AuditActorType;
import co.edu.uco.asistenciasuco.infrastructure.audit.model.AuditEvent;
import co.edu.uco.asistenciasuco.infrastructure.audit.model.AuditOutcome;
import co.edu.uco.asistenciasuco.infrastructure.observability.correlation.CorrelationIdContext;
import co.edu.uco.asistenciasuco.infrastructure.observability.tracing.opentelemetry.TraceContextSnapshot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * H-06 / HU172: publica en {@code dbo.AuditoriaEvento} (via {@link AuditEventPublisher}) los cambios que el Catalogo de
 * Parametros y MessageUcoLab hacen sobre la aplicacion, con valor anterior y nuevo en {@code metadata}. Como las otras fuentes
 * no HTTP, completa {@code httpMethod}, {@code path} y {@code httpStatus} con un origen explicito (la tabla los exige).
 */
public final class SincronizacionExternaAuditAdapter implements SincronizacionExternaAuditPort {

    static final String METODO_ORIGEN = "PULSAR";
    static final int ESTADO_APLICADO = 200;
    static final int ESTADO_RECHAZADO = 409;
    static final int MAX_VALOR = 240;
    private static final Logger LOGGER = LoggerFactory.getLogger(SincronizacionExternaAuditAdapter.class);

    private final AuditEventPublisher publisher;

    public SincronizacionExternaAuditAdapter(final AuditEventPublisher publisher) {
        this.publisher = Objects.requireNonNull(publisher, "El publicador de auditoria es obligatorio.");
    }

    @Override
    public void registrar(final RegistroSincronizacion registro) {
        try {
            publisher.publish(toEvent(registro));
        } catch (final RuntimeException e) {
            LOGGER.warn("No fue posible auditar la sincronizacion externa. accion={}, causa={}", registro.accion(),
                    e.getClass().getSimpleName());
        }
    }

    AuditEvent toEvent(final RegistroSincronizacion r) {
        final boolean actorExterno = r.actor() != null && !r.actor().isBlank();
        final boolean redactar = SensitiveDataSanitizer.isSensitiveKey(r.recurso());
        final Map<String, String> metadata = new LinkedHashMap<>();
        metadata.put("handlerType", "PULSAR");
        metadata.put("origen", r.origen().actorSistema());
        metadata.put("tipoEvento", r.tipoEvento());
        metadata.put("idEvento", r.idEvento());
        metadata.put("resultado", r.motivo());
        metadata.put("valorAnterior", valor(r.valorAnterior(), redactar));
        metadata.put("valorNuevo", valor(r.valorNuevo(), redactar));
        metadata.values().removeIf(Objects::isNull);
        return new AuditEvent(
                UUID.randomUUID(),
                OffsetDateTime.now(),
                actorExterno ? recortar(r.actor(), 120) : r.origen().actorSistema(),
                AuditActorType.SYSTEM,
                r.accion(),
                r.origen().tipoRecurso(),
                recortar(r.recurso(), 120),
                CorrelationIdContext.getAsString(),
                recortar(MDC.get(TraceContextSnapshot.TRACE_ID_MDC_KEY), 32),
                recortar(MDC.get(TraceContextSnapshot.SPAN_ID_MDC_KEY), 16),
                METODO_ORIGEN,
                r.origen().ruta(),
                r.exitoso() ? ESTADO_APLICADO : ESTADO_RECHAZADO,
                null,
                r.exitoso() ? null : recortar(r.motivo(), 120),
                r.exitoso() ? AuditOutcome.SUCCESS : AuditOutcome.FAILURE,
                metadata);
    }

    private static String valor(final String texto, final boolean redactar) {
        if (texto == null) {
            return null;
        }
        return redactar ? SensitiveDataSanitizer.REDACTED : recortar(texto, MAX_VALOR);
    }

    private static String recortar(final String texto, final int max) {
        if (texto == null) {
            return null;
        }
        return texto.length() > max ? texto.substring(0, max) : texto;
    }
}
