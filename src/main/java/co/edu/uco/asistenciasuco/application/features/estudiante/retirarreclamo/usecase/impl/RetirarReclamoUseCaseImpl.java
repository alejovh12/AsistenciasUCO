package co.edu.uco.asistenciasuco.application.features.estudiante.retirarreclamo.usecase.impl;

import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.exception.catalog.MensajeUsuarioErrorCode;
import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import co.edu.uco.asistenciasuco.application.features.estudiante.retirarreclamo.usecase.RetirarReclamoUseCase;
import co.edu.uco.asistenciasuco.application.features.estudiante.retirarreclamo.usecase.domain.RetirarReclamoDomain;
import co.edu.uco.asistenciasuco.application.features.asistencia.common.ReclamoEventoSupport;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.DestinatariosReclamoPort;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimePublisherPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.AsistenciaRepositoryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.security.InstitutionalScopePort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.Objects;

/**
 * CULM-001 A.2-7 (HU010/HU012): el estudiante autenticado retira su reclamo pendiente. La base de datos decide: el
 * reclamo debe ser suyo (REV_006, 404, sin revelar que existe) y estar pendiente (REV_007, 409); el estado pasa a
 * retirada ({@code X}) y el soporte se conserva (WORM y auditoria). Sin correo. H-39: tras el retiro se publica
 * {@code RECLAMO_ASISTENCIA_RETIRADO} al estudiante y al docente titular (solo ids; mejor esfuerzo) para que recarguen su bandeja.
 */
public final class RetirarReclamoUseCaseImpl implements RetirarReclamoUseCase {

    /** H-39: payload {@code {grupo, reclamo}}; audiencia DESTINATARIO (estudiante y docente titular). */
    public static final String EVENTO_RECLAMO_RETIRADO = "RECLAMO_ASISTENCIA_RETIRADO";
    private static final Logger LOGGER = LoggerFactory.getLogger(RetirarReclamoUseCaseImpl.class);

    private final InstitutionalScopePort scopePort;
    private final AsistenciaRepositoryPort asistenciaRepositoryPort;
    private final DestinatariosReclamoPort destinatariosPort;
    private final RealtimePublisherPort realtime;

    public RetirarReclamoUseCaseImpl(final InstitutionalScopePort scopePort, final AsistenciaRepositoryPort asistenciaRepositoryPort) {
        this.scopePort = Objects.requireNonNull(scopePort, "InstitutionalScopePort es obligatorio.");
        this.asistenciaRepositoryPort = Objects.requireNonNull(asistenciaRepositoryPort, "AsistenciaRepositoryPort es obligatorio.");
        this.destinatariosPort = null;
        this.realtime = evento -> {};
    }

    public RetirarReclamoUseCaseImpl(
            final InstitutionalScopePort scopePort,
            final AsistenciaRepositoryPort asistenciaRepositoryPort,
            final DestinatariosReclamoPort destinatariosPort,
            final RealtimePublisherPort realtime
    ) {
        this.scopePort = Objects.requireNonNull(scopePort, "InstitutionalScopePort es obligatorio.");
        this.asistenciaRepositoryPort = Objects.requireNonNull(asistenciaRepositoryPort, "AsistenciaRepositoryPort es obligatorio.");
        this.destinatariosPort = Objects.requireNonNull(destinatariosPort, "DestinatariosReclamoPort es obligatorio.");
        this.realtime = Objects.requireNonNull(realtime, "RealtimePublisherPort es obligatorio.");
    }

    @Override
    public String execute(final RetirarReclamoDomain domain) {
        if (domain == null || domain.idReclamo() == null) {
            throw new ValidationException(MensajeUsuarioErrorCode.VAL_APP_056);
        }
        if (domain.actorUsuarioId() == null) {
            throw new ValidationException(MensajeUsuarioErrorCode.VAL_APP_008);
        }
        scopePort.findEstudianteIdByUsuario(domain.actorUsuarioId())
                .orElseThrow(() -> new ForbiddenException(MensajeUsuarioErrorCode.ACC_APP_004));
        final String mensaje = asistenciaRepositoryPort.retirarSolicitudRevision(domain.idReclamo(), domain.actorUsuarioId());
        publicarEvento(domain);
        return mensaje;
    }

    /** H-39: tras el SP exitoso; un fallo de la consulta o del evento se registra y no cambia la respuesta. */
    private void publicarEvento(final RetirarReclamoDomain domain) {
        if (destinatariosPort == null) {
            return;
        }
        try {
            ReclamoEventoSupport.publicar(realtime, EVENTO_RECLAMO_RETIRADO,
                    destinatariosPort.consultarDestinatariosPorSolicitud(domain.idReclamo()),
                    Map.of("reclamo", domain.idReclamo().toString()));
        } catch (final RuntimeException exception) {
            LOGGER.warn("No fue posible publicar el evento del reclamo retirado {}: {}", domain.idReclamo(),
                    exception.getClass().getSimpleName());
        }
    }
}
