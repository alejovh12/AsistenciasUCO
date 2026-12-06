package co.edu.uco.asistenciasuco.application.secondaryports.repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * UTC-ZONA-001: hora local y zona con que se programo cada sesion futura ({@code dbo.SesionHorarioLocal}). Un evento futuro
 * con lugar se guarda como hora local + nombre de la zona; si cambian las reglas de la zona, el instante UTC se recalcula.
 */
public interface SesionHorarioLocalRepositoryPort {

    /** Sesion cuyo instante UTC cambio en la pasada porque cambiaron las reglas de su zona. */
    record SesionRecalculada(UUID idSesion, UUID idGrupo, Instant inicioAnteriorUtc, Instant finAnteriorUtc,
                             Instant inicioUtc, Instant finUtc) {
    }

    /**
     * Captura la hora local de las sesiones futuras que aun no la tienen (o que se reprogramaron) y recalcula su instante
     * UTC con las reglas actuales de la zona guardada ({@code usp_recalcular_sesiones_futuras_zona}).
     *
     * @return las sesiones cuyo instante cambio en esta pasada
     */
    List<SesionRecalculada> recalcularSesionesFuturas();
}
