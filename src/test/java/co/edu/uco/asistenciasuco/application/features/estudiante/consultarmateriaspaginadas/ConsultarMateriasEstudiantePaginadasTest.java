package co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas;

import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import co.edu.uco.asistenciasuco.application.features.asistencia.common.dto.IndicadoresAsistenciaDTO;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmaterias.primaryports.dto.MateriaEstudianteDTO;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.primaryports.dto.ConsultarMateriasEstudiantePaginadasDTO;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.primaryports.dto.MateriasEstudiantePaginaDTO;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.primaryports.interactor.ConsultarMateriasEstudiantePaginadasInteractor;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.primaryports.mapper.ConsultarMateriasEstudiantePaginadasMapper;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.usecase.domain.ConsultarMateriasEstudiantePaginadasDomain;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.usecase.impl.ConsultarMateriasEstudiantePaginadasUseCaseImpl;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.HorasProgramadasEstudianteQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.MateriaEstudianteQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.HorasProgramadasEstudianteProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.MateriaEstudianteProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.PaginaMateriasEstudianteProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.ResumenAsistenciaQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.security.InstitutionalScopePort;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** PAG-SERVIDOR lote 1: "Mis materias" del estudiante paginado en la base, con los mismos indicadores que la lista completa. */
class ConsultarMateriasEstudiantePaginadasTest {

    private static final UUID ACTOR = UUID.randomUUID();

    private final InstitutionalScopePort scopePort = mock(InstitutionalScopePort.class);
    private final MateriaEstudianteQueryPort queryPort = mock(MateriaEstudianteQueryPort.class);
    private final ResumenAsistenciaQueryPort resumenPort = mock(ResumenAsistenciaQueryPort.class);
    private final HorasProgramadasEstudianteQueryPort horasPort = mock(HorasProgramadasEstudianteQueryPort.class);
    private final ConsultarMateriasEstudiantePaginadasInteractor interactor = new ConsultarMateriasEstudiantePaginadasInteractor(
            new ConsultarMateriasEstudiantePaginadasUseCaseImpl(scopePort, queryPort, resumenPort, horasPort));

    @Test
    void la_pagina_lleva_codigo_docente_indicadores_y_carga_horaria() {
        final UUID grupo = UUID.randomUUID();
        when(scopePort.findEstudianteIdByUsuario(ACTOR)).thenReturn(Optional.of(UUID.randomUUID()));
        when(queryPort.consultarMateriasEstudiantePaginadas(ACTOR, "ana", 1, 15)).thenReturn(new PaginaMateriasEstudianteProjection(
                List.of(new MateriaEstudianteProjection(UUID.randomUUID(), "Calculo", grupo, "G1", 3, "I", "Inscrita", true,
                        "MAT101", "Ana Perez")), 16));
        final IndicadoresAsistenciaDTO indicadores = new IndicadoresAsistenciaDTO(10, new BigDecimal("20.00"),
                new BigDecimal("16.00"), new BigDecimal("3.00"), new BigDecimal("1.00"), BigDecimal.ZERO,
                new BigDecimal("15.00"), new BigDecimal("80.00"), "RIESGO", new BigDecimal("15.00"), new BigDecimal("20.00"));
        when(resumenPort.consultarResumenEstudiante(ACTOR)).thenReturn(List.of(
                new ResumenAsistenciaQueryPort.FilaResumen(grupo, UUID.randomUUID(), "Ana", "A", indicadores)));
        when(horasPort.consultarHorasProgramadas(ACTOR)).thenReturn(List.of(
                new HorasProgramadasEstudianteProjection(grupo, 24, new BigDecimal("48.00"))));

        final MateriasEstudiantePaginaDTO pagina = interactor.execute(new ConsultarMateriasEstudiantePaginadasDTO(ACTOR, " ana ", 1, 15));

        assertEquals(16, pagina.totalRegistros());
        final MateriaEstudianteDTO materia = pagina.materias().getFirst();
        assertEquals("MAT101", materia.codigoAsignatura());
        assertEquals("Ana Perez", materia.nombreDocente());
        assertEquals(indicadores, materia.indicadores());
        assertEquals(new BigDecimal("48.00"), materia.horasProgramadas());
        assertEquals(24, materia.sesionesProgramadas());
        assertTrue(materia.esMatriculaActiva());
    }

    @Test
    void sin_estudiante_es_403_y_no_consulta_la_base() {
        when(scopePort.findEstudianteIdByUsuario(ACTOR)).thenReturn(Optional.empty());

        assertThrows(ForbiddenException.class,
                () -> interactor.execute(new ConsultarMateriasEstudiantePaginadasDTO(ACTOR, null, null, null)));
        verify(queryPort, never()).consultarMateriasEstudiantePaginadas(any(), any(), anyInt(), anyInt());
    }

    @Test
    void una_pagina_vacia_no_consulta_indicadores() {
        when(scopePort.findEstudianteIdByUsuario(ACTOR)).thenReturn(Optional.of(UUID.randomUUID()));
        when(queryPort.consultarMateriasEstudiantePaginadas(ACTOR, null, 1, 10)).thenReturn(new PaginaMateriasEstudianteProjection(null, 0));

        final MateriasEstudiantePaginaDTO pagina = interactor.execute(new ConsultarMateriasEstudiantePaginadasDTO(ACTOR, null, null, null));

        assertTrue(pagina.materias().isEmpty());
        verify(resumenPort, never()).consultarResumenEstudiante(any());
        verify(horasPort, never()).consultarHorasProgramadas(any());
    }

    @Test
    void los_criterios_se_normalizan_y_el_usuario_es_obligatorio() {
        final ConsultarMateriasEstudiantePaginadasDomain criterios = ConsultarMateriasEstudiantePaginadasMapper.toDomain(
                new ConsultarMateriasEstudiantePaginadasDTO(ACTOR, "  ", 3, 50));
        assertNull(criterios.busqueda());
        assertEquals(3, criterios.pagina());
        assertEquals(50, criterios.tamano());
        assertThrows(ValidationException.class, () -> ConsultarMateriasEstudiantePaginadasMapper.toDomain(null));
    }

    @Test
    void la_materia_de_la_lista_completa_no_trae_codigo_ni_docente() {
        final MateriaEstudianteProjection sinExtras = new MateriaEstudianteProjection(UUID.randomUUID(), "Fisica", UUID.randomUUID(),
                "G2", 4, "R", "Retirada", false);
        assertNull(sinExtras.codigoAsignatura());
        assertNull(sinExtras.nombreDocente());
        assertFalse(sinExtras.esMatriculaActiva());
    }

    @Test
    void las_dependencias_son_obligatorias() {
        assertThrows(NullPointerException.class,
                () -> new ConsultarMateriasEstudiantePaginadasUseCaseImpl(null, queryPort, resumenPort, horasPort));
        assertThrows(NullPointerException.class,
                () -> new ConsultarMateriasEstudiantePaginadasUseCaseImpl(scopePort, null, resumenPort, horasPort));
        assertThrows(NullPointerException.class, () -> new ConsultarMateriasEstudiantePaginadasInteractor(null));
    }
}
