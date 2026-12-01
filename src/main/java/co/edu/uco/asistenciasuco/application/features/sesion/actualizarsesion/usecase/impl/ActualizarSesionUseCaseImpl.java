package co.edu.uco.asistenciasuco.application.features.sesion.actualizarsesion.usecase.impl;

import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.exception.catalog.MensajeUsuarioErrorCode;
import co.edu.uco.asistenciasuco.application.features.sesion.actualizarsesion.usecase.ActualizarSesionUseCase;
import co.edu.uco.asistenciasuco.application.features.sesion.actualizarsesion.usecase.domain.ActualizarSesionDomain;
import co.edu.uco.asistenciasuco.application.features.sesion.actualizarsesion.usecase.mapper.ActualizarSesionRepositoryMapper;
import co.edu.uco.asistenciasuco.application.secondaryports.notification.NotificacionPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.SesionCancelacionRepositoryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.SesionCancelacionRepositoryPort.DestinatarioSesionCancelada;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.SesionProcedenciaQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.SesionRepositoryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.projection.SesionProcedenciaRepositoryProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.security.InstitutionalScopePort;
import co.edu.uco.asistenciasuco.crosscutting.exception.CrosscuttingException;
import co.edu.uco.asistenciasuco.crosscutting.util.ObjectHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Actualiza el nombre y el horario de una sesion (la base de datos valida titularidad, solape, duracion maxima y dia unico). E2E H-23:
 * cuando la actualizacion MUEVE la fecha o la hora de una sesion aprobada y no cancelada, avisa a los estudiantes activos con
 * {@code SESION_REPROGRAMADA} (horario anterior y nuevo), igual que la cancelacion avisa con {@code SESION_CANCELADA}. El aviso es de mejor
 * esfuerzo: un fallo se registra y no cambia la respuesta. Renombrar sin mover el horario no avisa.
 */
public final class ActualizarSesionUseCaseImpl implements ActualizarSesionUseCase {

    private static final Logger LOGGER = LoggerFactory.getLogger(ActualizarSesionUseCaseImpl.class);

    private final SesionRepositoryPort sesionRepositoryPort;
    private final InstitutionalScopePort institutionalScopePort;
    private final SesionProcedenciaQueryPort sesiones;
    private final SesionCancelacionRepositoryPort destinatarios;
    private final NotificacionPort notificaciones;

    public ActualizarSesionUseCaseImpl(
            final SesionRepositoryPort sesionRepositoryPort,
            final InstitutionalScopePort institutionalScopePort,
            final SesionProcedenciaQueryPort sesiones,
            final SesionCancelacionRepositoryPort destinatarios,
            final NotificacionPort notificaciones
    ) {
        this.sesionRepositoryPort = Objects.requireNonNull(sesionRepositoryPort, "SesionRepositoryPort es obligatorio.");
        this.institutionalScopePort = Objects.requireNonNull(institutionalScopePort, "InstitutionalScopePort es obligatorio.");
        this.sesiones = Objects.requireNonNull(sesiones, "SesionProcedenciaQueryPort es obligatorio.");
        this.destinatarios = Objects.requireNonNull(destinatarios, "SesionCancelacionRepositoryPort es obligatorio.");
        this.notificaciones = Objects.requireNonNull(notificaciones, "NotificacionPort es obligatorio.");
    }

    @Override
    public void execute(final ActualizarSesionDomain domain) {
        if (ObjectHelper.isNull(domain)) {
            throw new CrosscuttingException("El dominio para actualizar sesion es obligatorio.");
        }

        // Solo chequeo de rol docente: el docente resuelto no se persiste ni se propaga.
        institutionalScopePort.findDocenteIdByUsuario(domain.getUsuarioEjecutor())
                .orElseThrow(() -> new ForbiddenException(MensajeUsuarioErrorCode.ACC_APP_003));
        final Optional<SesionProcedenciaRepositoryProjection> antes = leerSesionAntes(domain);
        sesionRepositoryPort.actualizarSesion(ActualizarSesionRepositoryMapper.toRepositoryDTO(domain));
        antes.filter(AvisoSesionReprogramada::admiteAviso)
                .filter(s -> AvisoSesionReprogramada.cambiaHorario(s, domain.getFechaHoraInicio(), domain.getFechaHoraFin(),
                        domain.getContratoTemporal()))
                .ifPresent(s -> avisarEstudiantes(s, domain));
    }

    /** Lectura del horario vigente; si falla, la actualizacion sigue (solo se pierde el aviso). */
    private Optional<SesionProcedenciaRepositoryProjection> leerSesionAntes(final ActualizarSesionDomain domain) {
        try {
            return sesiones.consultarSesion(domain.getSesion());
        } catch (final RuntimeException exception) {
            LOGGER.warn("No fue posible leer el horario anterior de la sesion {}: {}", domain.getSesion(),
                    exception.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    private void avisarEstudiantes(final SesionProcedenciaRepositoryProjection antes, final ActualizarSesionDomain domain) {
        try {
            final List<DestinatarioSesionCancelada> estudiantes =
                    destinatarios.consultarDestinatariosSesionProgramada(domain.getSesion(), domain.getUsuarioEjecutor());
            if (!estudiantes.isEmpty()) {
                notificaciones.notificar(AvisoSesionReprogramada.construir(antes, estudiantes, domain.getContratoTemporal()));
            }
        } catch (final RuntimeException exception) {
            LOGGER.warn("No fue posible avisar la reprogramacion de la sesion {} a los estudiantes: {}", domain.getSesion(),
                    exception.getClass().getSimpleName());
        }
    }
}
