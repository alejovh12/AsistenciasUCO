package co.edu.uco.asistenciasuco.application.features.admin.consultarhistorialcierres.usecase.mapper;

import co.edu.uco.asistenciasuco.application.features.admin.consultarhistorialcierres.usecase.domain.CierrePeriodoReporteDomain;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.CierrePeriodoReporteProjection;

/** Proyeccion de la base a dominio del reporte de cierre masivo (F-ADM-006); la comparten la lista completa y la paginada. */
public final class HistorialCierreRepositoryMapper {

    private HistorialCierreRepositoryMapper() {
    }

    public static CierrePeriodoReporteDomain toDomain(final CierrePeriodoReporteProjection p) {
        return new CierrePeriodoReporteDomain(
                p.id(),
                p.periodoCodigo(),
                p.fechaEjecucion(),
                p.totalEstudiantesProcesados(),
                p.totalMateriasAfectadas(),
                p.totalAprobadosAsistencia(),
                p.totalReprobadosFallas(),
                p.estado(),
                p.ejecutadoPor());
    }
}
