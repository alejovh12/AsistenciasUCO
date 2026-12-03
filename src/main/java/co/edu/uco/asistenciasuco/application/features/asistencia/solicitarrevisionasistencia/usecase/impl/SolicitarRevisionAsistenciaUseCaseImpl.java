package co.edu.uco.asistenciasuco.application.features.asistencia.solicitarrevisionasistencia.usecase.impl;

import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.exception.catalog.MensajeUsuarioErrorCode;
import co.edu.uco.asistenciasuco.application.features.asistencia.solicitarrevisionasistencia.usecase.SolicitarRevisionAsistenciaUseCase;
import co.edu.uco.asistenciasuco.application.features.asistencia.solicitarrevisionasistencia.usecase.domain.SolicitarRevisionAsistenciaDomain;
import co.edu.uco.asistenciasuco.application.features.asistencia.solicitarrevisionasistencia.usecase.mapper.SolicitarRevisionAsistenciaRepositoryMapper;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.DestinatariosReclamoPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.DestinatarioReclamoProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.notification.Notificacion;
import co.edu.uco.asistenciasuco.application.secondaryports.notification.NotificacionPort;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimePublisherPort;
import co.edu.uco.asistenciasuco.application.features.asistencia.common.ReclamoEventoSupport;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.AsistenciaRepositoryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.security.InstitutionalScopePort;
import co.edu.uco.asistenciasuco.crosscutting.exception.CrosscuttingException;
import co.edu.uco.asistenciasuco.crosscutting.util.ObjectHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Implementacion del caso de uso solicitar revision de asistencia.
 */
public final class SolicitarRevisionAsistenciaUseCaseImpl implements SolicitarRevisionAsistenciaUseCase {

    /** H-39: payload {@code {grupo, sesion}}; audiencia DESTINATARIO (estudiante y docente titular). */
    public static final String EVENTO_RECLAMO_RADICADO = "RECLAMO_ASISTENCIA_RADICADO";
    private static final Logger LOGGER = LoggerFactory.getLogger(SolicitarRevisionAsistenciaUseCaseImpl.class);

    private final AsistenciaRepositoryPort asistenciaRepositoryPort;
    private final InstitutionalScopePort institutionalScopePort;
    private final NotificacionPort notificacionPort;
    private final DestinatariosReclamoPort destinatariosPort;
    private final RealtimePublisherPort realtime;

    public SolicitarRevisionAsistenciaUseCaseImpl(
            final AsistenciaRepositoryPort asistenciaRepositoryPort,
            final InstitutionalScopePort institutionalScopePort
    ) {
        this(asistenciaRepositoryPort, institutionalScopePort, notificacion -> {}, null);
    }

    public SolicitarRevisionAsistenciaUseCaseImpl(
            final AsistenciaRepositoryPort asistenciaRepositoryPort,
            final InstitutionalScopePort institutionalScopePort,
            final NotificacionPort notificacionPort,
            final DestinatariosReclamoPort destinatariosPort
    ) {
        this(asistenciaRepositoryPort, institutionalScopePort, notificacionPort, destinatariosPort, evento -> {});
    }

    public SolicitarRevisionAsistenciaUseCaseImpl(
            final AsistenciaRepositoryPort asistenciaRepositoryPort,
            final InstitutionalScopePort institutionalScopePort,
            final NotificacionPort notificacionPort,
            final DestinatariosReclamoPort destinatariosPort,
            final RealtimePublisherPort realtime
    ) {
        this.realtime = Objects.requireNonNull(realtime, "RealtimePublisherPort es obligatorio.");
        this.asistenciaRepositoryPort = Objects.requireNonNull(asistenciaRepositoryPort, "El puerto de salida AsistenciaRepositoryPort es obligatorio.");
        this.institutionalScopePort = Objects.requireNonNull(institutionalScopePort, "InstitutionalScopePort es obligatorio.");
        this.notificacionPort = notificacionPort != null ? notificacionPort : notificacion -> {};
        this.destinatariosPort = destinatariosPort;
    }

    @Override
    public void execute(final SolicitarRevisionAsistenciaDomain domain) {
        if (ObjectHelper.isNull(domain)) {
            throw new CrosscuttingException("El dominio para solicitar revision de asistencia es obligatorio.");
        }
        final var estudianteId = institutionalScopePort.findEstudianteIdByUsuario(domain.getUsuario())
                .orElseThrow(() -> new ForbiddenException(MensajeUsuarioErrorCode.ACC_APP_004));
        asistenciaRepositoryPort.solicitarRevisionAsistencia(
                SolicitarRevisionAsistenciaRepositoryMapper.toRepositoryDTO(domain, estudianteId)
        );
        avisar(domain, estudianteId);
    }

    /** H-39: al estudiante y al docente titular (solo ids), para que recarguen su bandeja y el contador de «Justificaciones». Mejor esfuerzo. */
    private void publicarEvento(final SolicitarRevisionAsistenciaDomain domain, final List<DestinatarioReclamoProjection> destinatarios) {
        try {
            ReclamoEventoSupport.publicar(realtime, EVENTO_RECLAMO_RADICADO, destinatarios, Map.of("sesion", domain.getSesion().toString()));
        } catch (final RuntimeException exception) {
            LOGGER.warn("No fue posible publicar el evento del reclamo radicado de la sesión {}: {}",
                    domain.getSesion(), exception.getClass().getSimpleName());
        }
    }

    private void avisar(final SolicitarRevisionAsistenciaDomain domain, final UUID estudianteId) {
        if (destinatariosPort == null) {
            return;
        }
        try {
            final List<DestinatarioReclamoProjection> destinatarios =
                    destinatariosPort.consultarDestinatariosPorSesion(domain.getSesion(), estudianteId);
            if (destinatarios == null || destinatarios.isEmpty()) {
                return;
            }
            publicarEvento(domain, destinatarios);
            final DestinatarioReclamoProjection contexto = destinatarios.getFirst();
            final String grupo = contexto.nombreGrupo() != null && !contexto.nombreGrupo().isBlank()
                    ? contexto.nombreGrupo() : "el grupo";
            final String fecha = contexto.fechaSesion() != null && !contexto.fechaSesion().isBlank()
                    ? contexto.fechaSesion() : "la sesión";
            final String estudiante = destinatarios.stream()
                    .filter(d -> "ESTUDIANTE".equalsIgnoreCase(d.rol()))
                    .map(DestinatarioReclamoProjection::nombreCompleto)
                    .findFirst()
                    .orElse("el estudiante");

            final List<Notificacion.Destinatario> dests = destinatarios.stream()
                    .filter(d -> "DOCENTE".equalsIgnoreCase(d.rol()))
                    .map(d -> new Notificacion.Destinatario(d.rol(), d.idUsuario(), d.nombreCompleto(), d.correo()))
                    .toList();

            if (!dests.isEmpty()) {
                final String asunto = "Nueva solicitud de revisión de asistencia en " + grupo;
                final String mensaje = "El estudiante " + estudiante + " radicó una solicitud de revisión de asistencia para la sesión del "
                        + fecha + " en el grupo " + grupo + ". Motivo: " + domain.getJustificacion();
                final Map<String, String> datos = new LinkedHashMap<>();
                datos.put("grupo", grupo);
                datos.put("estudiante", estudiante);
                datos.put("fecha", fecha);
                if (domain.getJustificacion() != null) {
                    datos.put("motivo", domain.getJustificacion());
                }
                notificacionPort.notificar(new Notificacion(
                        Notificacion.TIPO_RECLAMO_ASISTENCIA_RADICADO,
                        asunto,
                        mensaje,
                        dests,
                        datos
                ));
            }
        } catch (final RuntimeException exception) {
            LOGGER.warn("No fue posible enviar el aviso de reclamo de asistencia para la sesión {}: {}",
                    domain.getSesion(), exception.getClass().getSimpleName());
        }
    }
}
