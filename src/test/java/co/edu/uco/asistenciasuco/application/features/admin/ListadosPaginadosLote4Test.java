package co.edu.uco.asistenciasuco.application.features.admin;

import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import co.edu.uco.asistenciasuco.application.features.admin.consultarhistorialcierrespaginado.primaryports.ConsultarHistorialCierresPaginadoInputPort;
import co.edu.uco.asistenciasuco.application.features.admin.consultarhistorialcierrespaginado.usecase.impl.ConsultarHistorialCierresPaginadoUseCaseImpl;
import co.edu.uco.asistenciasuco.application.features.coordinador.consultarperiodosacademicospaginados.primaryports.ConsultarPeriodosAcademicosPaginadosInputPort;
import co.edu.uco.asistenciasuco.application.features.coordinador.consultarperiodosacademicospaginados.usecase.impl.ConsultarPeriodosAcademicosPaginadosUseCaseImpl;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.HistorialCierrePeriodoQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.PeriodoAcademicoQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.CierrePeriodoReporteProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.PaginaProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.PeriodoAcademicoProjection;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** PAG-SERVIDOR lote 4: periodos e historial de cierres masivos paginados en la base (casos de uso). */
class ListadosPaginadosLote4Test {

    private static final UUID ACTOR = UUID.randomUUID();
    private static final UUID ID = UUID.randomUUID();

    private final PeriodoAcademicoQueryPort periodoPort = mock(PeriodoAcademicoQueryPort.class);
    private final HistorialCierrePeriodoQueryPort cierrePort = mock(HistorialCierrePeriodoQueryPort.class);

    @Test
    void periodos_normaliza_busqueda_y_estado_y_devuelve_el_item_de_la_lista_completa() {
        when(periodoPort.consultarPeriodosAcademicosPaginados(ACTOR, "2027", "ACTIVO", 2, 5)).thenReturn(new PaginaProjection<>(
                List.of(new PeriodoAcademicoProjection(ID, UUID.randomUUID(), "UCO", "2027-1", "20271", LocalDate.of(2027, 1, 20),
                        LocalDate.of(2027, 6, 10), 2027, "ACTIVO")), 6));

        final var resultado = new ConsultarPeriodosAcademicosPaginadosUseCaseImpl(periodoPort).execute(
                new ConsultarPeriodosAcademicosPaginadosInputPort.Comando(ACTOR, " 2027 ", " activo ", 2, 5));

        assertEquals(6, resultado.totalElementos());
        assertEquals(2, resultado.numeroPagina());
        assertEquals(5, resultado.tamanoPagina());
        assertEquals("2027-1", resultado.elementos().getFirst().nombre());
        assertEquals("ACTIVO", resultado.elementos().getFirst().estado());
    }

    @Test
    void periodos_sin_filtros_usa_la_pagina_por_defecto() {
        when(periodoPort.consultarPeriodosAcademicosPaginados(ACTOR, null, null, 1, 10)).thenReturn(new PaginaProjection<>(List.of(), 0));

        final var resultado = new ConsultarPeriodosAcademicosPaginadosUseCaseImpl(periodoPort).execute(
                new ConsultarPeriodosAcademicosPaginadosInputPort.Comando(ACTOR, " ", " ", null, null));

        assertEquals(0, resultado.totalElementos());
        assertEquals(1, resultado.numeroPagina());
        assertEquals(10, resultado.tamanoPagina());
    }

    @Test
    void historial_mapea_como_la_lista_completa() {
        final OffsetDateTime fecha = OffsetDateTime.parse("2026-12-01T15:00:00Z");
        when(cierrePort.consultarHistorialCierresPaginado(ACTOR, 1, 10)).thenReturn(new PaginaProjection<>(
                List.of(new CierrePeriodoReporteProjection(ID, "2026-2", fecha, 10, 4, 7, 3, "COMPLETADO", "admin-1")), 11));

        final var resultado = new ConsultarHistorialCierresPaginadoUseCaseImpl(cierrePort).execute(
                new ConsultarHistorialCierresPaginadoInputPort.Comando(ACTOR, null, null));

        assertEquals(11, resultado.totalElementos());
        final var reporte = resultado.elementos().getFirst();
        assertEquals(ID, reporte.id());
        assertEquals("2026-2", reporte.periodoCodigo());
        assertEquals(7, reporte.totalAprobadosAsistencia());
        assertEquals("COMPLETADO", reporte.estado());
    }

    @Test
    void sin_usuario_o_sin_comando_es_validacion() {
        final var periodos = new ConsultarPeriodosAcademicosPaginadosUseCaseImpl(periodoPort);
        final var historial = new ConsultarHistorialCierresPaginadoUseCaseImpl(cierrePort);
        final var sinUsuario = new ConsultarHistorialCierresPaginadoInputPort.Comando(null, 1, 10);
        assertThrows(ValidationException.class, () -> periodos.execute(null));
        assertThrows(ValidationException.class, () -> historial.execute(null));
        assertThrows(ValidationException.class, () -> historial.execute(sinUsuario));
    }
}
