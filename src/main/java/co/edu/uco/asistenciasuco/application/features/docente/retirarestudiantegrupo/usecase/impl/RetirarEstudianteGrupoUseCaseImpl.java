package co.edu.uco.asistenciasuco.application.features.docente.retirarestudiantegrupo.usecase.impl;

import co.edu.uco.asistenciasuco.application.features.alertainasistencia.common.TextoAviso;
import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.exception.catalog.MensajeUsuarioErrorCode;
import co.edu.uco.asistenciasuco.application.features.docente.retirarestudiantegrupo.usecase.RetirarEstudianteGrupoUseCase;
import co.edu.uco.asistenciasuco.application.features.docente.retirarestudiantegrupo.usecase.domain.RetirarEstudianteGrupoDomain;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.RetiroEstudianteGrupoPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.DestinatarioRetiroProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.notification.Notificacion;
import co.edu.uco.asistenciasuco.application.secondaryports.notification.NotificacionPort;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimeEvent;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimePublisherPort;
import co.edu.uco.asistenciasuco.application.secondaryports.security.InstitutionalScopePort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * HU051: el docente titular retira a un estudiante de su grupo. El rol DOCENTE no basta: Application exige un docente
 * institucional y el SP revalida la titularidad, el periodo vigente y la matricula activa. Tras el retiro se avisa al
 * estudiante, al docente y al coordinador del programa; el aviso es de mejor esfuerzo y nunca revierte el retiro. H-39: tambien se publica
 * {@code ESTUDIANTE_RETIRADO} al estudiante y al docente titular (solo ids; mejor esfuerzo) para que recarguen «Mis materias».
 */
public final class RetirarEstudianteGrupoUseCaseImpl implements RetirarEstudianteGrupoUseCase {

    /** H-39: payload {@code {grupo, estudiante}}; audiencia DESTINATARIO (el estudiante y el docente titular). */
    public static final String EVENTO_ESTUDIANTE_RETIRADO = "ESTUDIANTE_RETIRADO";
    static final String ROL_ESTUDIANTE = "ESTUDIANTE";
    static final String ROL_DOCENTE = "DOCENTE";
    private static final Logger LOGGER = LoggerFactory.getLogger(RetirarEstudianteGrupoUseCaseImpl.class);

    private final InstitutionalScopePort scopePort;
    private final RetiroEstudianteGrupoPort retiroPort;
    private final NotificacionPort notificacionPort;
    private final RealtimePublisherPort realtime;

    public RetirarEstudianteGrupoUseCaseImpl(
            final InstitutionalScopePort scopePort,
            final RetiroEstudianteGrupoPort retiroPort,
            final NotificacionPort notificacionPort
    ) {
        this(scopePort, retiroPort, notificacionPort, evento -> {});
    }

    public RetirarEstudianteGrupoUseCaseImpl(
            final InstitutionalScopePort scopePort,
            final RetiroEstudianteGrupoPort retiroPort,
            final NotificacionPort notificacionPort,
            final RealtimePublisherPort realtime
    ) {
        this.realtime = Objects.requireNonNull(realtime, "RealtimePublisherPort es obligatorio.");
        this.scopePort = Objects.requireNonNull(scopePort, "InstitutionalScopePort es obligatorio.");
        this.retiroPort = Objects.requireNonNull(retiroPort, "RetiroEstudianteGrupoPort es obligatorio.");
        this.notificacionPort = Objects.requireNonNull(notificacionPort, "NotificacionPort es obligatorio.");
    }

    @Override
    public void execute(final RetirarEstudianteGrupoDomain domain) {
        scopePort.findDocenteIdByUsuario(domain.actorUsuarioId())
                .orElseThrow(() -> new ForbiddenException(MensajeUsuarioErrorCode.ACC_APP_003));

        retiroPort.retirarEstudiante(domain.grupoId(), domain.estudianteId(), domain.motivo(), domain.actorUsuarioId());
        avisar(domain);
    }

    private void avisar(final RetirarEstudianteGrupoDomain domain) {
        try {
            final List<DestinatarioRetiroProjection> destinatarios =
                    retiroPort.consultarDestinatarios(domain.grupoId(), domain.estudianteId(), domain.actorUsuarioId());
            if (destinatarios.isEmpty()) {
                return;
            }
            publicarEvento(domain, destinatarios);
            notificacionPort.notificar(construirAviso(domain, destinatarios));
        } catch (final RuntimeException exception) {
            // El retiro ya quedo confirmado en la DB: un fallo del aviso se registra pero no se propaga.
            LOGGER.warn("No fue posible enviar el aviso de retiro del grupo {}: {}", domain.grupoId(),
                    exception.getClass().getSimpleName());
        }
    }

    /** H-39: payload {@code {grupo, estudiante}} (ids); destinatarios el estudiante y el docente titular (no el coordinador). */
    private void publicarEvento(final RetirarEstudianteGrupoDomain domain, final List<DestinatarioRetiroProjection> destinatarios) {
        try {
            final Set<UUID> usuarios = destinatarios.stream()
                    .filter(d -> ROL_ESTUDIANTE.equals(d.rol()) || ROL_DOCENTE.equals(d.rol()))
                    .map(DestinatarioRetiroProjection::idUsuario)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toUnmodifiableSet());
            if (usuarios.isEmpty()) {
                return;
            }
            realtime.publish(RealtimeEvent.paraDestinatarios(EVENTO_ESTUDIANTE_RETIRADO,
                    Map.of("grupo", domain.grupoId().toString(), "estudiante", domain.estudianteId().toString()), usuarios));
        } catch (final RuntimeException exception) {
            LOGGER.warn("No fue posible publicar el evento de retiro del grupo {}: {}", domain.grupoId(),
                    exception.getClass().getSimpleName());
        }
    }

    private static Notificacion construirAviso(
            final RetirarEstudianteGrupoDomain domain,
            final List<DestinatarioRetiroProjection> destinatarios
    ) {
        final DestinatarioRetiroProjection contexto = destinatarios.getFirst();
        final String estudiante = destinatarios.stream()
                .filter(destinatario -> "ESTUDIANTE".equals(destinatario.rol()))
                .map(DestinatarioRetiroProjection::nombreCompleto)
                .findFirst()
                .orElse("el estudiante");
        final String grupo = TextoAviso.grupoConAsignatura(contexto.nombreGrupo(), contexto.nombreAsignatura());
        final String asunto = "Retiro del grupo " + grupo;
        final String mensaje = "Se retiro a " + estudiante + " del grupo " + grupo + ". Motivo: " + domain.motivo();
        return new Notificacion(
                Notificacion.TIPO_RETIRO_ESTUDIANTE_GRUPO,
                asunto,
                mensaje,
                destinatarios.stream()
                        .map(destinatario -> new Notificacion.Destinatario(destinatario.rol(), destinatario.idUsuario(),
                                destinatario.nombreCompleto(), destinatario.correo()))
                        .toList(),
                Map.of("idGrupo", domain.grupoId().toString(),
                        "idEstudiante", domain.estudianteId().toString(),
                        "motivo", domain.motivo(),
                        "grupo", grupo,
                        "estudiante", estudiante));
    }
}
