package co.edu.uco.asistenciasuco.application.secondaryports.academic;

import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.CierrePeriodoReporteProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.PaginaProjection;

import java.util.List;
import java.util.UUID;

/**
 * Puerto secundario para consultar el historial de reportes de cierre masivo de periodo (F-ADM-006).
 */
public interface HistorialCierrePeriodoQueryPort {
    List<CierrePeriodoReporteProjection> consultarHistorialCierres();

    /**
     * PAG-SERVIDOR lote 4: una pagina del historial ({@code usp_consultar_historial_cierres_masivos_paginado}); el SP exige el perfil
     * ADMINISTRADOR (SEC_001, 403) y la paginacion valida (PAG_001, 400).
     */
    PaginaProjection<CierrePeriodoReporteProjection> consultarHistorialCierresPaginado(UUID usuarioEjecutor, int pagina, int tamano);
}
