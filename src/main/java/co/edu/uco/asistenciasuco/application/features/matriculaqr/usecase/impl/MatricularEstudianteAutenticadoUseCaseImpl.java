package co.edu.uco.asistenciasuco.application.features.matriculaqr.usecase.impl;

import co.edu.uco.asistenciasuco.application.features.matriculaqr.MatriculaQrAccesoPolicy;
import co.edu.uco.asistenciasuco.application.features.matriculaqr.usecase.MatricularEstudianteAutenticadoUseCase;
import co.edu.uco.asistenciasuco.application.secondaryports.notification.Notificacion;
import co.edu.uco.asistenciasuco.application.secondaryports.notification.NotificacionPort;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimeEvent;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimePublisherPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.MatriculaQrRepositoryPort;
import co.edu.uco.asistenciasuco.application.security.InstitutionalRole;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * HU176B (CA-04): un estudiante con sesion iniciada se matricula con el token o PIN. No crea cuentas ni toca el proveedor
 * de identidad. Tras el commit publica {@code ESTUDIANTE_MATRICULADO} (sin datos personales).
 *
 * <p>H-52: con una matricula nueva se encola el correo {@code MATRICULA_CONFIRMADA_ESTUDIANTE} (asignatura, grupo, docente y periodo).
 * Repetir el PIN o el token ya usado responde MQR_004 desde la base de datos y nunca llega al aviso, por lo que no hay correo duplicado.
 * El aviso es de mejor esfuerzo: un fallo se registra y no revierte la matricula ya confirmada.</p>
 */
public final class MatricularEstudianteAutenticadoUseCaseImpl implements MatricularEstudianteAutenticadoUseCase {

    public static final String EVENTO_MATRICULADO = "ESTUDIANTE_MATRICULADO";
    static final String SIN_DEFINIR = "por definir";
    static final String SALUDO_ESTUDIANTE = "estudiante";
    private static final Logger LOGGER = LoggerFactory.getLogger(MatricularEstudianteAutenticadoUseCaseImpl.class);

    private final MatriculaQrAccesoPolicy acceso;
    private final MatriculaQrRepositoryPort repositorio;
    private final RealtimePublisherPort realtime;
    private final NotificacionPort notificacionPort;

    public MatricularEstudianteAutenticadoUseCaseImpl(
            final MatriculaQrAccesoPolicy acceso,
            final MatriculaQrRepositoryPort repositorio,
            final RealtimePublisherPort realtime,
            final NotificacionPort notificacionPort
    ) {
        this.acceso = Objects.requireNonNull(acceso, "MatriculaQrAccesoPolicy es obligatoria.");
        this.repositorio = Objects.requireNonNull(repositorio, "MatriculaQrRepositoryPort es obligatorio.");
        this.realtime = Objects.requireNonNull(realtime, "RealtimePublisherPort es obligatorio.");
        this.notificacionPort = Objects.requireNonNull(notificacionPort, "NotificacionPort es obligatorio.");
    }

    @Override
    public Resultado execute(final Comando comando) {
        Objects.requireNonNull(comando, "El comando para matricular al estudiante es obligatorio.");
        acceso.exigirHabilitada();
        acceso.exigirRedCampus(comando.direccionIp());
        ValidarTokenMatriculaUseCaseImpl.exigirUnaSolaCredencial(comando.token(), comando.pin());
        final MatriculaQrRepositoryPort.MatriculaRealizada matricula = repositorio.matricularAutenticado(
                new MatriculaQrRepositoryPort.CredencialMatricula(comando.token(), comando.pin()),
                comando.usuarioEjecutor(), comando.programaId());
        realtime.publish(RealtimeEvent.of(EVENTO_MATRICULADO, Map.of("grupo", matricula.idGrupo().toString(), "origen", "QR")));
        avisarMatriculaConfirmada(matricula, comando.usuarioEjecutor());
        return new Resultado(matricula.idGrupo());
    }

    /** Aviso de mejor esfuerzo: la matricula ya quedo confirmada en la base de datos. */
    private void avisarMatriculaConfirmada(final MatriculaQrRepositoryPort.MatriculaRealizada matricula, final UUID usuario) {
        try {
            repositorio.consultarDatosConfirmacion(matricula.idGrupo(), usuario)
                    .ifPresent(datos -> notificacionPort.notificar(construirAviso(matricula.idGrupo(), usuario, datos)));
        } catch (final RuntimeException exception) {
            LOGGER.warn("No fue posible registrar el aviso de matricula confirmada del grupo {}: {}",
                    matricula.idGrupo(), exception.getClass().getSimpleName());
        }
    }

    private static Notificacion construirAviso(
            final UUID idGrupo,
            final UUID usuario,
            final MatriculaQrRepositoryPort.DatosConfirmacionMatricula datos
    ) {
        final String estudiante = conValor(datos.nombreEstudiante(), SALUDO_ESTUDIANTE);
        final String asignatura = conValor(datos.nombreAsignatura(), SIN_DEFINIR);
        final String grupo = conValor(datos.nombreGrupo(), SIN_DEFINIR);
        final String docente = conValor(datos.nombreDocente(), SIN_DEFINIR);
        final String periodo = conValor(datos.nombrePeriodo(), SIN_DEFINIR);
        return new Notificacion(
                Notificacion.TIPO_MATRICULA_CONFIRMADA_ESTUDIANTE,
                "Matrícula confirmada: " + asignatura,
                "Hola " + estudiante + ". Su matrícula en la asignatura " + asignatura + ", grupo " + grupo
                        + ", con el docente " + docente + ", periodo " + periodo + ", quedó confirmada.",
                List.of(new Notificacion.Destinatario(InstitutionalRole.ESTUDIANTE.name(), usuario, null, null)),
                Map.of("estudiante", estudiante,
                        "asignatura", asignatura,
                        "grupo", grupo,
                        "docente", docente,
                        "periodo", periodo,
                        "idGrupo", idGrupo.toString()));
    }

    private static String conValor(final String texto, final String respaldo) {
        return texto == null || texto.isBlank() ? respaldo : texto.strip();
    }
}
