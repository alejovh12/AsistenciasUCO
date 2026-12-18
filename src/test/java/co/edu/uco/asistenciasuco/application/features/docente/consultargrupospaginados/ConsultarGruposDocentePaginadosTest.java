package co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados;

import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.primaryports.dto.ConsultarGruposDocentePaginadosDTO;
import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.primaryports.dto.GruposDocentePaginaDTO;
import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.primaryports.interactor.ConsultarGruposDocentePaginadosInteractor;
import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.primaryports.mapper.ConsultarGruposDocentePaginadosMapper;
import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.usecase.domain.ConsultarGruposDocentePaginadosDomain;
import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.usecase.impl.ConsultarGruposDocentePaginadosUseCaseImpl;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.AsignaturaDocenteQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.AsignaturaDocenteProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.PaginaAsignaturasDocenteProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.security.InstitutionalScopePort;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** PAG-SERVIDOR lote 1: "Mis grupos" del docente paginado en la base. */
class ConsultarGruposDocentePaginadosTest {

    private static final UUID ACTOR = UUID.randomUUID();
    private static final UUID TIPO = UUID.randomUUID();
    private static final UUID GRUPO = UUID.randomUUID();

    private final InstitutionalScopePort scopePort = mock(InstitutionalScopePort.class);
    private final AsignaturaDocenteQueryPort queryPort = mock(AsignaturaDocenteQueryPort.class);
    private final ConsultarGruposDocentePaginadosInteractor interactor =
            new ConsultarGruposDocentePaginadosInteractor(new ConsultarGruposDocentePaginadosUseCaseImpl(scopePort, queryPort));

    @Test
    void pasa_los_filtros_a_la_base_y_devuelve_la_pagina_con_el_codigo_y_el_total() {
        when(scopePort.findDocenteIdByUsuario(ACTOR)).thenReturn(Optional.of(UUID.randomUUID()));
        when(queryPort.consultarAsignaturasDocentePaginadas(ACTOR, "calculo", TIPO, GRUPO, false, 2, 15)).thenReturn(
                new PaginaAsignaturasDocenteProjection(List.of(new AsignaturaDocenteProjection(UUID.randomUUID(), "Calculo", GRUPO,
                        "G1", UUID.randomUUID(), "Sistemas", TIPO, "Pregrado", 12, 30, "Ana", UUID.randomUUID(), "2026-2", "MAT101")),
                        31));

        final GruposDocentePaginaDTO pagina = interactor.execute(
                new ConsultarGruposDocentePaginadosDTO(ACTOR, "  calculo ", TIPO, GRUPO, null, 2, 15));

        assertEquals(31, pagina.totalRegistros());
        assertEquals(1, pagina.grupos().size());
        assertEquals("MAT101", pagina.grupos().getFirst().codigoAsignatura());
        assertEquals(GRUPO, pagina.grupos().getFirst().idGrupo());
        assertEquals(30, pagina.grupos().getFirst().capacidadMaximaPermitida());
        assertEquals("2026-2", pagina.grupos().getFirst().nombrePeriodoAcademico());
    }

    @Test
    void sin_docente_institucional_es_403_y_no_consulta_la_base() {
        when(scopePort.findDocenteIdByUsuario(ACTOR)).thenReturn(Optional.empty());

        assertThrows(ForbiddenException.class,
                () -> interactor.execute(new ConsultarGruposDocentePaginadosDTO(ACTOR, null, null, null, null, null, null)));
        verify(queryPort, never()).consultarAsignaturasDocentePaginadas(any(), any(), any(), any(), anyBoolean(), anyInt(), anyInt());
    }

    @Test
    void sin_resultados_devuelve_pagina_vacia() {
        when(scopePort.findDocenteIdByUsuario(ACTOR)).thenReturn(Optional.of(UUID.randomUUID()));
        when(queryPort.consultarAsignaturasDocentePaginadas(ACTOR, null, null, null, false, 1, 10))
                .thenReturn(new PaginaAsignaturasDocenteProjection(null, 0));

        final GruposDocentePaginaDTO pagina = interactor.execute(new ConsultarGruposDocentePaginadosDTO(ACTOR, " ", null, null, null, null, null));

        assertTrue(pagina.grupos().isEmpty());
        assertEquals(0, pagina.totalRegistros());
    }

    @Test
    void los_criterios_se_normalizan_y_el_usuario_es_obligatorio() {
        final ConsultarGruposDocentePaginadosDomain criterios = ConsultarGruposDocentePaginadosMapper.toDomain(
                new ConsultarGruposDocentePaginadosDTO(ACTOR, "", null, null, null, null, null));
        assertNull(criterios.busqueda());
        assertFalse(criterios.soloPeriodoVigente());
        assertEquals(ConsultarGruposDocentePaginadosDomain.PAGINA_PREDETERMINADA, criterios.pagina());
        assertEquals(ConsultarGruposDocentePaginadosDomain.TAMANO_PREDETERMINADO, criterios.tamano());
        assertThrows(ValidationException.class, () -> ConsultarGruposDocentePaginadosMapper.toDomain(null));
    }

    @Test
    void solo_periodo_vigente_llega_a_la_base_para_el_inicio_del_docente() {
        // N-04: "Asignaturas a cargo" del inicio cuenta solo los grupos del periodo vigente; "Mis grupos" no manda el filtro.
        when(scopePort.findDocenteIdByUsuario(ACTOR)).thenReturn(Optional.of(UUID.randomUUID()));
        when(queryPort.consultarAsignaturasDocentePaginadas(ACTOR, null, null, null, true, 1, 10))
                .thenReturn(new PaginaAsignaturasDocenteProjection(List.of(), 4));

        final GruposDocentePaginaDTO pagina = interactor.execute(
                new ConsultarGruposDocentePaginadosDTO(ACTOR, null, null, null, true, null, null));

        assertEquals(4, pagina.totalRegistros());
        verify(queryPort).consultarAsignaturasDocentePaginadas(ACTOR, null, null, null, true, 1, 10);
    }

    @Test
    void las_dependencias_son_obligatorias() {
        assertThrows(NullPointerException.class, () -> new ConsultarGruposDocentePaginadosUseCaseImpl(null, queryPort));
        assertThrows(NullPointerException.class, () -> new ConsultarGruposDocentePaginadosUseCaseImpl(scopePort, null));
        assertThrows(NullPointerException.class, () -> new ConsultarGruposDocentePaginadosInteractor(null));
    }
}
