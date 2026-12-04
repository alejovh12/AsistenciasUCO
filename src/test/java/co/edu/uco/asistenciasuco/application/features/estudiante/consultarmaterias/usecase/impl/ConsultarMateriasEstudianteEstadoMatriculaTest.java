package co.edu.uco.asistenciasuco.application.features.estudiante.consultarmaterias.usecase.impl;

import co.edu.uco.asistenciasuco.application.features.asistencia.common.dto.IndicadoresAsistenciaDTO;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmaterias.primaryports.dto.MateriaEstudianteDTO;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmaterias.primaryports.mapper.ConsultarMateriasEstudianteMapper;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmaterias.usecase.domain.MateriaEstudianteDomain;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarresumenmaterias.usecase.impl.ConsultarResumenMateriasEstudianteUseCaseImpl;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.MateriaEstudianteQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.ResumenMateriasEstudianteQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.MateriaEstudianteProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.ResumenMateriasEstudianteProjection;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * E2E H-18: la lista de materias incluye las matriculas canceladas por inasistencia y las retiradas del periodo vigente, con el estado de
 * la matricula tal como lo entrega la BD ({@code codigoEstadoMatricula}, {@code nombreEstadoMatricula}, {@code esMatriculaActiva}). El
 * backend no traduce el texto. El resumen del tablero sigue contando solo matriculas activas (lo calcula {@code usp_consultar_resumen_materias_estudiante}).
 */
class ConsultarMateriasEstudianteEstadoMatriculaTest {

    private final InstitutionalScopePort scopePort = mock(InstitutionalScopePort.class);
    private final MateriaEstudianteQueryPort queryPort = mock(MateriaEstudianteQueryPort.class);
    private final ResumenAsistenciaQueryPort resumenPort = mock(ResumenAsistenciaQueryPort.class);
    private final ConsultarMateriasEstudianteUseCaseImpl useCase = new ConsultarMateriasEstudianteUseCaseImpl(scopePort, queryPort, resumenPort);

    @Test
    void cada_materia_conserva_el_estado_de_matricula_de_la_bd_hasta_el_dto() {
        final UUID actor = UUID.randomUUID();
        final UUID grupoActivo = UUID.randomUUID();
        final UUID grupoCancelado = UUID.randomUUID();
        when(scopePort.findEstudianteIdByUsuario(actor)).thenReturn(Optional.of(UUID.randomUUID()));
        when(queryPort.consultarMateriasEstudiante(actor)).thenReturn(List.of(
                new MateriaEstudianteProjection(UUID.randomUUID(), "Calculo", grupoActivo, "G1", 3, "I", "Inscrito", true),
                new MateriaEstudianteProjection(UUID.randomUUID(), "Fisica", grupoCancelado, "G2", 4, "CI", "Cancelada por inasistencia", false)));
        final IndicadoresAsistenciaDTO indicadores = new IndicadoresAsistenciaDTO(10, new BigDecimal("20.00"),
                new BigDecimal("16.00"), new BigDecimal("3.00"), new BigDecimal("1.00"), BigDecimal.ZERO,
                new BigDecimal("15.00"), new BigDecimal("80.00"), "RIESGO", new BigDecimal("15.00"), new BigDecimal("20.00"));
        when(resumenPort.consultarResumenEstudiante(actor)).thenReturn(List.of(
                new ResumenAsistenciaQueryPort.FilaResumen(grupoCancelado, UUID.randomUUID(), "Ana", "A", indicadores)));

        final List<MateriaEstudianteDomain> dominios = useCase.execute(actor);
        final List<MateriaEstudianteDTO> dtos = dominios.stream().map(ConsultarMateriasEstudianteMapper::toDTO).toList();

        assertEquals(2, dtos.size());
        assertEquals("I", dtos.get(0).codigoEstadoMatricula());
        assertEquals("Inscrito", dtos.get(0).nombreEstadoMatricula());
        assertTrue(dtos.get(0).esMatriculaActiva());
        assertEquals("CI", dtos.get(1).codigoEstadoMatricula());
        assertEquals("Cancelada por inasistencia", dtos.get(1).nombreEstadoMatricula());
        assertFalse(dtos.get(1).esMatriculaActiva());
        assertEquals(indicadores, dtos.get(1).indicadores());
        assertEquals(4, dtos.get(1).creditos());
    }

    @Test
    void el_resumen_del_tablero_solo_transporta_lo_que_cuenta_la_bd_sobre_matriculas_activas() {
        final UUID actor = UUID.randomUUID();
        final ResumenMateriasEstudianteQueryPort resumen = mock(ResumenMateriasEstudianteQueryPort.class);
        when(scopePort.findEstudianteIdByUsuario(actor)).thenReturn(Optional.of(UUID.randomUUID()));
        when(resumen.consultarResumen(actor)).thenReturn(new ResumenMateriasEstudianteProjection(2, 1, new BigDecimal("4.50"), 7));

        final var resultado = new ConsultarResumenMateriasEstudianteUseCaseImpl(scopePort, resumen).execute(actor);

        assertEquals(2, resultado.totalMaterias());
        assertEquals(1, resultado.materiasEnRiesgo());
        verify(resumen).consultarResumen(actor);
    }

    @Test
    void las_formas_previas_sin_estado_de_matricula_quedan_activas() {
        final UUID asignatura = UUID.randomUUID();
        final UUID grupo = UUID.randomUUID();
        final IndicadoresAsistenciaDTO sin = IndicadoresAsistenciaDTO.sinSesiones(null, null);

        final MateriaEstudianteProjection proyeccion = new MateriaEstudianteProjection(asignatura, "A", grupo, "G", 3);
        final MateriaEstudianteDomain dominio = new MateriaEstudianteDomain(asignatura, "A", grupo, "G", sin, 3, BigDecimal.ONE, 2);
        final MateriaEstudianteDTO dto = new MateriaEstudianteDTO(asignatura, "A", grupo, "G", sin, 3, BigDecimal.ONE, 2);

        assertTrue(proyeccion.esMatriculaActiva());
        assertNull(proyeccion.codigoEstadoMatricula());
        assertNull(proyeccion.nombreEstadoMatricula());
        assertTrue(dominio.esMatriculaActiva());
        assertNull(dominio.codigoEstadoMatricula());
        assertTrue(dto.esMatriculaActiva());
        assertNull(dto.nombreEstadoMatricula());
        assertTrue(new MateriaEstudianteProjection(asignatura, "A", grupo, "G").esMatriculaActiva());
        assertTrue(new MateriaEstudianteDomain(asignatura, "A", grupo, "G").esMatriculaActiva());
        assertTrue(new MateriaEstudianteDTO(asignatura, "A", grupo, "G").esMatriculaActiva());
    }
}
