package co.edu.uco.asistenciasuco.application.features.sesion.actualizarsesion.usecase.impl;

import co.edu.uco.asistenciasuco.application.features.sesion.common.ContratoHorarioSesion;
import co.edu.uco.asistenciasuco.application.features.sesion.common.EstadoHorarioSesion;
import co.edu.uco.asistenciasuco.application.features.sesionmanual.common.AvisoSesionSupport;
import co.edu.uco.asistenciasuco.application.secondaryports.notification.Notificacion;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.SesionCancelacionRepositoryPort.DestinatarioSesionCancelada;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.projection.SesionProcedenciaRepositoryProjection;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * E2E H-23: decide si una actualizacion cambia la fecha u hora de una sesion y arma el aviso {@code SESION_REPROGRAMADA}
 * (UNA notificacion con todos los estudiantes activos, con el horario anterior y el nuevo en la hora institucional).
 * Renombrar la sesion sin mover su horario no avisa. Las horas se comparan como instantes: una sesion v1 guarda la hora local
 * de la institucion y una v2 el instante UTC, de modo que confirmar el mismo instante por v2 no cuenta como cambio.
 */
final class AvisoSesionReprogramada {

    private static final String ROL_ESTUDIANTE = "ESTUDIANTE";

    private AvisoSesionReprogramada() {
    }

    /** Verdadero si la actualizacion mueve el inicio o el fin de la sesion que existia. */
    static boolean cambiaHorario(final SesionProcedenciaRepositoryProjection antes, final LocalDateTime inicioNuevo,
                                 final LocalDateTime finNuevo, final ContratoHorarioSesion contratoNuevo) {
        final boolean anteriorUtc = EstadoHorarioSesion.desdeProcedencia(antes.procedenciaTemporal()) == EstadoHorarioSesion.CONFIRMADA;
        final boolean nuevoUtc = contratoNuevo == ContratoHorarioSesion.UTC_CONFIRMADO_V2;
        return !instante(antes.fechaHoraInicio(), anteriorUtc).equals(instante(inicioNuevo, nuevoUtc))
                || !instante(antes.fechaHoraFin(), anteriorUtc).equals(instante(finNuevo, nuevoUtc));
    }

    /** La sesion pendiente de aprobacion o cancelada no se avisa a los estudiantes (no la ven o ya no existe). */
    static boolean admiteAviso(final SesionProcedenciaRepositoryProjection antes) {
        return !antes.pendienteAprobacion() && antes.cancelacion() == null;
    }

    static Notificacion construir(final SesionProcedenciaRepositoryProjection antes, final List<DestinatarioSesionCancelada> destinatarios,
                                  final ContratoHorarioSesion contratoNuevo) {
        final DestinatarioSesionCancelada referencia = destinatarios.getFirst();
        final boolean anteriorUtc = EstadoHorarioSesion.desdeProcedencia(antes.procedenciaTemporal()) == EstadoHorarioSesion.CONFIRMADA;
        final LocalDateTime inicioAnterior = comoUtc(antes.fechaHoraInicio(), anteriorUtc);
        final LocalDateTime finAnterior = comoUtc(antes.fechaHoraFin(), anteriorUtc);
        final boolean nuevoUtc = contratoNuevo == ContratoHorarioSesion.UTC_CONFIRMADO_V2;
        final LocalDateTime inicioNuevo = comoUtc(referencia.fechaHoraInicio(), nuevoUtc);
        final LocalDateTime finNuevo = comoUtc(referencia.fechaHoraFin(), nuevoUtc);
        final String asignatura = AvisoSesionSupport.valor(referencia.nombreAsignatura());
        final String grupo = AvisoSesionSupport.valor(referencia.nombreGrupo());
        final String docente = AvisoSesionSupport.valor(referencia.nombreDocente());
        final Map<String, String> datos = new HashMap<>();
        datos.put("estudiante", AvisoSesionSupport.SALUDO_ESTUDIANTES);
        datos.put("asignatura", asignatura);
        datos.put("grupo", grupo);
        datos.put("fechaAnterior", AvisoSesionSupport.fecha(inicioAnterior));
        datos.put("horaInicioAnterior", AvisoSesionSupport.hora(inicioAnterior));
        datos.put("horaFinAnterior", AvisoSesionSupport.hora(finAnterior));
        datos.put("fecha", AvisoSesionSupport.fecha(inicioNuevo));
        datos.put("horaInicio", AvisoSesionSupport.hora(inicioNuevo));
        datos.put("horaFin", AvisoSesionSupport.hora(finNuevo));
        datos.put("docente", docente);
        datos.put("idSesion", antes.sesion().toString());
        final String asunto = "Clase reprogramada: " + asignatura + " (" + datos.get("fecha") + ")";
        final String mensaje = "Hola " + AvisoSesionSupport.SALUDO_ESTUDIANTES + ". El docente " + docente + " reprogramó la clase de "
                + asignatura + " del grupo " + grupo + ". Antes: " + datos.get("fechaAnterior") + " de " + datos.get("horaInicioAnterior")
                + " a " + datos.get("horaFinAnterior") + ". Ahora: " + datos.get("fecha") + " de " + datos.get("horaInicio") + " a "
                + datos.get("horaFin") + ".";
        return new Notificacion(
                Notificacion.TIPO_SESION_REPROGRAMADA,
                asunto,
                mensaje,
                destinatarios.stream()
                        .map(d -> new Notificacion.Destinatario(ROL_ESTUDIANTE, d.idUsuario(), d.nombreCompleto(), d.correo()))
                        .toList(),
                datos);
    }

    private static Instant instante(final LocalDateTime valor, final boolean utc) {
        return utc ? valor.toInstant(ZoneOffset.UTC) : valor.atZone(AvisoSesionSupport.ZONA_INSTITUCIONAL).toInstant();
    }

    /** Hora almacenada -> LocalDateTime UTC (los textos del aviso convierten desde UTC a la hora institucional). */
    private static LocalDateTime comoUtc(final LocalDateTime valor, final boolean utc) {
        return utc ? valor : LocalDateTime.ofInstant(instante(valor, false), ZoneOffset.UTC);
    }
}
