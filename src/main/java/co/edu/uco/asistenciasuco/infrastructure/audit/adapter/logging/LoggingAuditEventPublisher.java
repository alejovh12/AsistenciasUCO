package co.edu.uco.asistenciasuco.infrastructure.audit.adapter.logging;

import co.edu.uco.asistenciasuco.crosscutting.sanitization.SensitiveDataSanitizer;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository.AuditEventJpaRepository;
import co.edu.uco.asistenciasuco.infrastructure.audit.model.AuditEvent;
import co.edu.uco.asistenciasuco.infrastructure.audit.contract.AuditEventPublisher;
import co.edu.uco.asistenciasuco.infrastructure.observability.correlation.CorrelationIdContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.slf4j.spi.LoggingEventBuilder;
import org.springframework.beans.factory.ObjectProvider;

public final class LoggingAuditEventPublisher implements AuditEventPublisher {

    private static final Logger LOGGER = LoggerFactory.getLogger(LoggingAuditEventPublisher.class);
    private final AuditEventJpaRepository repository;

    public LoggingAuditEventPublisher(final ObjectProvider<AuditEventJpaRepository> repositoryProvider) {
        this.repository = repositoryProvider.getIfAvailable();
    }

    @Override
    public void publish(final AuditEvent event) {
        LOGGER.atInfo()
                .addKeyValue("eventType", "AUDIT")
                .addKeyValue("auditId", event.id())
                .addKeyValue("actorId", safe(event.actorId(), 120))
                .addKeyValue("actorType", event.actorType())
                .addKeyValue("action", safe(event.action(), 120))
                .addKeyValue("resourceType", safe(event.resourceType(), 120))
                .addKeyValue("resourceId", safe(event.resourceId(), 120))
                .addKeyValue("occurredAt", event.occurredAt())
                .addKeyValue("httpMethod", safe(event.httpMethod(), 16))
                .addKeyValue("path", safe(event.path(), 240))
                .addKeyValue("httpStatus", event.httpStatus())
                .addKeyValue("clientIp", safe(event.clientIp(), 80))
                .addKeyValue("errorCode", safe(event.errorCode(), 120))
                .addKeyValue("result", event.outcome())
                .addKeyValue("metadata", SensitiveDataSanitizer.sanitizeMetadata(event.metadata()))
                .log("Audit event published.");

        if (repository != null) {
            try {
                repository.insert(event);
            } catch (Exception exception) {
                final LoggingEventBuilder fallo = LOGGER.atError()
                        .setCause(exception)
                        .addKeyValue("eventType", "AUDIT_PERSISTENCE_FAILED")
                        .addKeyValue("auditId", event.id())
                        .addKeyValue("action", event.action())
                        .addKeyValue("resourceType", event.resourceType())
                        .addKeyValue("resourceId", event.resourceId())
                        .addKeyValue("traceId", event.traceId());
                // El codificador JSON ya escribe correlationId desde el MDC; repetirlo hace que descarte la linea.
                if (MDC.get(CorrelationIdContext.MDC_KEY) == null) {
                    fallo.addKeyValue(CorrelationIdContext.MDC_KEY, event.correlationId());
                }
                fallo.log("Audit persistence failed.");
            }
        } else {
            LOGGER.warn("Audit repository is not available. Skipping durable persistence for current context.");
        }
    }

    private String safe(final String value, final int maxLength) {
        return SensitiveDataSanitizer.sanitizeForLog(value, maxLength);
    }
}
