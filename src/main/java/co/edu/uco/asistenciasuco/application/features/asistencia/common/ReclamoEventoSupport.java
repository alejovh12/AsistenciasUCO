package co.edu.uco.asistenciasuco.application.features.asistencia.common;

import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.DestinatarioReclamoProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimeEvent;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimePublisherPort;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * H-39: publica los eventos realtime de reclamo de asistencia ({@code RECLAMO_ASISTENCIA_RADICADO}, {@code _RETIRADO} y
 * {@code _RESUELTO}). La audiencia es DESTINATARIO: solo el estudiante y el docente titular del grupo, tomados de los destinatarios que
 * ya consulta cada caso de uso para el aviso por correo. El payload lleva solo ids (nunca nombres, correos ni motivos). Sin destinatarios o
 * sin grupo no se publica nada. Quien llama aisla el fallo (mejor esfuerzo).
 */
public final class ReclamoEventoSupport {

    static final String ROL_ESTUDIANTE = "ESTUDIANTE";
    static final String ROL_DOCENTE = "DOCENTE";

    private ReclamoEventoSupport() {
    }

    /**
     * @param extras campos adicionales del payload (solo ids o valores no personales); se agrega {@code grupo}.
     * @return {@code true} si se publico el evento
     */
    public static boolean publicar(final RealtimePublisherPort realtime, final String tipo,
                                   final List<DestinatarioReclamoProjection> destinatarios, final Map<String, String> extras) {
        Objects.requireNonNull(realtime, "RealtimePublisherPort es obligatorio.");
        if (destinatarios == null) {
            return false;
        }
        final Set<UUID> usuarios = destinatarios.stream()
                .filter(d -> ROL_ESTUDIANTE.equalsIgnoreCase(d.rol()) || ROL_DOCENTE.equalsIgnoreCase(d.rol()))
                .map(DestinatarioReclamoProjection::idUsuario)
                .filter(Objects::nonNull)
                .collect(Collectors.toUnmodifiableSet());
        final UUID grupo = destinatarios.stream()
                .map(DestinatarioReclamoProjection::idGrupo)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
        if (usuarios.isEmpty() || grupo == null) {
            return false;
        }
        final Map<String, Object> payload = new HashMap<>(extras);
        payload.put("grupo", grupo.toString());
        realtime.publish(RealtimeEvent.paraDestinatarios(tipo, payload, usuarios));
        return true;
    }
}
