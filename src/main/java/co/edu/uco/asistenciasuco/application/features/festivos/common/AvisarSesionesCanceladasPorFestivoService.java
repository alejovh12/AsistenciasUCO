package co.edu.uco.asistenciasuco.application.features.festivos.common;

import co.edu.uco.asistenciasuco.application.features.sesionmanual.common.AvisoSesionSupport;
import co.edu.uco.asistenciasuco.application.secondaryports.notification.Notificacion;
import co.edu.uco.asistenciasuco.application.secondaryports.notification.NotificacionPort;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimeEvent;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimePublisherPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.DiaFestivoRepositoryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.DiaFestivoRepositoryPort.DestinatarioFestivo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * E2E P3 (Ola 4 F-09): tras recargar los festivos de un anio, avisa lo que la recarga cancelo, igual que la cancelacion del coordinador y el
 * receso academico: UN correo por persona (docente titular o estudiante activo) con el resumen de sus clases canceladas (outbox de
 * notificaciones) y el evento {@code SESION_CANCELADA} (tipo {@code FESTIVO}) de cada grupo afectado, dirigido a sus estudiantes.
 * Los avisos son de mejor esfuerzo: un fallo se registra (WARN) y no revierte la recarga ni cambia la respuesta.
 */
public final class AvisarSesionesCanceladasPorFestivoService {

    public static final String EVENTO_SESION_CANCELADA = "SESION_CANCELADA";
    /** Valor de {@code tipo} del evento {@code SESION_CANCELADA} cuando la cancelacion viene de un dia festivo. */
    public static final String TIPO_CANCELACION_FESTIVO = "FESTIVO";
    private static final String SEPARADOR = "; ";
    private static final Logger LOGGER = LoggerFactory.getLogger(AvisarSesionesCanceladasPorFestivoService.class);

    private final DiaFestivoRepositoryPort repositorio;
    private final NotificacionPort notificaciones;
    private final RealtimePublisherPort realtime;

    public AvisarSesionesCanceladasPorFestivoService(final DiaFestivoRepositoryPort repositorio, final NotificacionPort notificaciones,
                                                     final RealtimePublisherPort realtime) {
        this.repositorio = Objects.requireNonNull(repositorio, "DiaFestivoRepositoryPort es obligatorio.");
        this.notificaciones = Objects.requireNonNull(notificaciones, "NotificacionPort es obligatorio.");
        this.realtime = Objects.requireNonNull(realtime, "RealtimePublisherPort es obligatorio.");
    }

    /** Avisa las sesiones que cancelo la ultima aplicacion de festivos hecha con la correlacion vigente; nunca lanza. */
    public void avisar(final UUID usuarioEjecutor) {
        final List<DestinatarioFestivo> filas;
        try {
            filas = repositorio.consultarDestinatariosAplicacion(usuarioEjecutor);
        } catch (final RuntimeException exception) {
            LOGGER.warn("No fue posible consultar los destinatarios del aviso de festivos: {}", exception.getClass().getSimpleName());
            return;
        }
        for (final List<DestinatarioFestivo> clasesDeLaPersona : agruparPorPersona(filas).values()) {
            try {
                notificaciones.notificar(construirAviso(clasesDeLaPersona));
            } catch (final RuntimeException exception) {
                LOGGER.warn("No fue posible avisar la cancelacion por festivo a {}: {}", clasesDeLaPersona.getFirst().idUsuario(),
                        exception.getClass().getSimpleName());
            }
        }
        publicarEventos(filas);
    }

    /** Agrupa las filas (persona, sesion) por rol y persona, sin repetir una sesion, en el orden en que llegan. */
    private static Map<String, List<DestinatarioFestivo>> agruparPorPersona(final List<DestinatarioFestivo> filas) {
        final Map<String, List<DestinatarioFestivo>> porPersona = new LinkedHashMap<>();
        final Set<String> vistas = new HashSet<>();
        for (final DestinatarioFestivo fila : filas) {
            if (fila.idUsuario() == null) {
                continue;
            }
            final String persona = fila.rolDestinatario() + ":" + fila.idUsuario();
            if (vistas.add(persona + ":" + fila.idSesion())) {
                porPersona.computeIfAbsent(persona, ignorada -> new ArrayList<>()).add(fila);
            }
        }
        return porPersona;
    }

    private static Notificacion construirAviso(final List<DestinatarioFestivo> clasesDeLaPersona) {
        final DestinatarioFestivo persona = clasesDeLaPersona.getFirst();
        final boolean docente = DestinatarioFestivo.ROL_DOCENTE.equals(persona.rolDestinatario());
        final String nombre = AvisoSesionSupport.valor(persona.nombreCompleto());
        final String motivo = clasesDeLaPersona.stream().map(DestinatarioFestivo::motivoCancelacion).filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new)).stream().collect(Collectors.joining(SEPARADOR));
        final String clases = clasesDeLaPersona.stream()
                .sorted(Comparator.comparing(DestinatarioFestivo::fechaHoraInicio, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(AvisarSesionesCanceladasPorFestivoService::describirClase)
                .collect(Collectors.joining(SEPARADOR));
        final Map<String, String> datos = new HashMap<>();
        datos.put(docente ? "docente" : "estudiante", nombre);
        datos.put("motivo", motivo);
        datos.put("clases", clases);
        return new Notificacion(
                docente ? Notificacion.TIPO_FESTIVO_CLASES_CANCELADAS_DOCENTE : Notificacion.TIPO_FESTIVO_CLASES_CANCELADAS_ESTUDIANTE,
                "Clases canceladas por día festivo",
                "Hola " + nombre + ". " + motivo + (docente
                        ? ". Estas clases suyas quedaron canceladas y no requieren toma de asistencia: "
                        : ". Estas clases quedaron canceladas y no cuentan como inasistencia: ") + clases + ".",
                List.of(new Notificacion.Destinatario(persona.rolDestinatario(), persona.idUsuario(), persona.nombreCompleto(), persona.correo())),
                datos);
    }

    /** {@code Asignatura, G01 de Asignatura, dd/MM/yyyy HH:mm a HH:mm} en la hora institucional. */
    private static String describirClase(final DestinatarioFestivo clase) {
        return AvisoSesionSupport.valor(clase.nombreAsignatura()) + ", " + AvisoSesionSupport.valor(clase.nombreGrupo()) + ", "
                + AvisoSesionSupport.fecha(clase.fechaHoraInicio()) + " " + AvisoSesionSupport.hora(clase.fechaHoraInicio()) + " a "
                + AvisoSesionSupport.hora(clase.fechaHoraFin());
    }

    /** UN evento {@code SESION_CANCELADA} por grupo afectado (con la primera de sus sesiones), dirigido a los estudiantes de ESE grupo. */
    private void publicarEventos(final List<DestinatarioFestivo> filas) {
        final Map<UUID, DestinatarioFestivo> primeraPorGrupo = new LinkedHashMap<>();
        final Map<UUID, Set<UUID>> estudiantesPorGrupo = new HashMap<>();
        for (final DestinatarioFestivo fila : filas) {
            if (fila.idGrupo() == null) {
                continue;
            }
            if (fila.idSesion() != null) {
                primeraPorGrupo.putIfAbsent(fila.idGrupo(), fila);
            }
            if (DestinatarioFestivo.ROL_ESTUDIANTE.equals(fila.rolDestinatario()) && fila.idUsuario() != null) {
                estudiantesPorGrupo.computeIfAbsent(fila.idGrupo(), ignorado -> new HashSet<>()).add(fila.idUsuario());
            }
        }
        for (final DestinatarioFestivo sesion : primeraPorGrupo.values()) {
            final Map<String, Object> payload = new HashMap<>();
            payload.put("grupo", sesion.idGrupo().toString());
            payload.put("sesion", sesion.idSesion().toString());
            payload.put("tipo", TIPO_CANCELACION_FESTIVO);
            if (sesion.fechaHoraInicio() != null) {
                payload.put("fechaHoraInicioUtc", sesion.fechaHoraInicio().toInstant(ZoneOffset.UTC).toString());
            }
            try {
                realtime.publish(RealtimeEvent.paraDestinatarios(EVENTO_SESION_CANCELADA, payload,
                        estudiantesPorGrupo.getOrDefault(sesion.idGrupo(), Set.of())));
            } catch (final RuntimeException exception) {
                LOGGER.warn("No fue posible publicar el evento de festivo en el grupo {}: {}", sesion.idGrupo(),
                        exception.getClass().getSimpleName());
            }
        }
    }
}
