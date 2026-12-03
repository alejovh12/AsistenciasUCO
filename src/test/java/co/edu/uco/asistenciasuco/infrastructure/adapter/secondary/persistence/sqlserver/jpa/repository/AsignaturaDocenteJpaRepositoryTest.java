package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository;

import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.AsignaturaDocenteProjection;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.entity.UvDocenteEntity;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.entity.UvProgramaEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** HU058: las asignaturas del docente traen el tipo de programa (nivel formativo) desde uv_programa. */
class AsignaturaDocenteJpaRepositoryTest {

    private static final UUID DOCENTE = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID PROGRAMA = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID TIPO = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID PERIODO = UUID.fromString("44444444-4444-4444-4444-444444444444");

    private final EntityManager entityManager = mock(EntityManager.class);
    @SuppressWarnings("unchecked")
    private final TypedQuery<UvDocenteEntity> docentes = mock(TypedQuery.class);
    @SuppressWarnings("unchecked")
    private final TypedQuery<UvProgramaEntity> programas = mock(TypedQuery.class);
    @SuppressWarnings("unchecked")
    private final TypedQuery<Object[]> grupos = mock(TypedQuery.class);
    private final AsignaturaDocenteJpaRepository repository = new AsignaturaDocenteJpaRepository(entityManager);

    @Test
    void constructor_rechaza_entity_manager_nulo() {
        assertThrows(NullPointerException.class, () -> new AsignaturaDocenteJpaRepository(null));
    }

    @Test
    void T_058_PAT_01_agrega_el_tipo_de_programa_de_cada_grupo() {
        final UvDocenteEntity conPrograma = fila(PROGRAMA);
        final UvDocenteEntity sinPrograma = fila(null);
        final UvProgramaEntity programa = mock(UvProgramaEntity.class);
        when(programa.id()).thenReturn(PROGRAMA);
        when(programa.idTipoPrograma()).thenReturn(TIPO);
        when(programa.nombreTipoPrograma()).thenReturn("pregrado");
        prepararDocentes(List.of(conPrograma, sinPrograma));
        when(entityManager.createQuery(AsignaturaDocenteJpaRepository.HQL_PROGRAMAS, UvProgramaEntity.class))
                .thenReturn(programas);
        when(programas.setParameter(anyString(), any())).thenReturn(programas);
        when(programas.getResultList()).thenReturn(List.of(programa));

        final List<AsignaturaDocenteProjection> resultado = repository.consultarAsignaturasDocente(DOCENTE);

        assertEquals(TIPO, resultado.get(0).idTipoPrograma());
        assertEquals("pregrado", resultado.get(0).nombreTipoPrograma());
        assertNull(resultado.get(1).idTipoPrograma());
        assertNull(resultado.get(1).nombreTipoPrograma());
    }

    @Test
    void T_058_PAT_02_sin_programas_no_consulta_uv_programa() {
        prepararDocentes(List.of(fila(null)));

        final List<AsignaturaDocenteProjection> resultado = repository.consultarAsignaturasDocente(DOCENTE);

        assertNull(resultado.getFirst().idTipoPrograma());
        verify(entityManager, never()).createQuery(AsignaturaDocenteJpaRepository.HQL_PROGRAMAS, UvProgramaEntity.class);
    }

    @Test
    void T_APP04_01_el_conteo_del_grupo_coexiste_con_el_tipo_de_programa() {
        final UvDocenteEntity fila = fila(PROGRAMA);
        final UUID grupo = UUID.randomUUID();
        when(fila.idGrupo()).thenReturn(grupo);
        final UvProgramaEntity programa = mock(UvProgramaEntity.class);
        when(programa.id()).thenReturn(PROGRAMA);
        when(programa.idTipoPrograma()).thenReturn(TIPO);
        when(programa.nombreTipoPrograma()).thenReturn("pregrado");
        prepararDocentes(List.of(fila));
        when(entityManager.createQuery(AsignaturaDocenteJpaRepository.HQL_PROGRAMAS, UvProgramaEntity.class))
                .thenReturn(programas);
        when(programas.setParameter(anyString(), any())).thenReturn(programas);
        when(programas.getResultList()).thenReturn(List.of(programa));
        when(grupos.getResultList()).thenReturn(List.<Object[]>of(new Object[]{grupo, 7, 30, PERIODO, "2026-2"}));

        final AsignaturaDocenteProjection resultado = repository.consultarAsignaturasDocente(DOCENTE).getFirst();

        assertEquals(7, resultado.estudiantesActivos());
        // Certificación Fase 3: el cupo máximo real del grupo, para que el hub no muestre uno inventado.
        assertEquals(30, resultado.capacidadMaximaPermitida());
        // E2E H-32: el periodo del grupo viaja con el conteo (una sola consulta a uv_grupo)
        assertEquals(PERIODO, resultado.idPeriodoAcademico());
        assertEquals("2026-2", resultado.nombrePeriodoAcademico());
        assertEquals(TIPO, resultado.idTipoPrograma());
        assertEquals("pregrado", resultado.nombreTipoPrograma());
        verify(grupos).setParameter("idsGrupo", List.of(grupo));
    }

    @Test
    void E2E_H32_un_grupo_de_varios_programas_sale_una_sola_vez() {
        final UUID grupo = UUID.randomUUID();
        final UvDocenteEntity primero = fila(null);
        final UvDocenteEntity segundoPrograma = fila(null);
        final UvDocenteEntity otroGrupo = fila(null);
        when(primero.idGrupo()).thenReturn(grupo);
        when(segundoPrograma.idGrupo()).thenReturn(grupo);
        when(primero.nombrePrograma()).thenReturn("Administracion");
        when(segundoPrograma.nombrePrograma()).thenReturn("Sistemas");
        final UUID idOtroGrupo = otroGrupo.idGrupo();
        prepararDocentes(List.of(primero, segundoPrograma, otroGrupo));

        final List<AsignaturaDocenteProjection> resultado = repository.consultarAsignaturasDocente(DOCENTE);

        assertEquals(2, resultado.size(), "uv_docente repite el grupo por programa; el docente lo ve una vez");
        assertEquals("Administracion", resultado.getFirst().nombrePrograma());
        assertEquals(grupo, resultado.getFirst().idGrupo());
        assertEquals(idOtroGrupo, resultado.get(1).idGrupo());
    }

    @Test
    void E2E_H32_dos_grupos_con_el_mismo_nombre_de_periodos_distintos_traen_su_periodo() {
        final UUID periodoViejo = UUID.fromString("55555555-5555-5555-5555-555555555555");
        final UvDocenteEntity delPeriodoActual = fila(null);
        final UvDocenteEntity delPeriodoViejo = fila(null);
        final UUID grupoActual = delPeriodoActual.idGrupo();
        final UUID grupoViejo = delPeriodoViejo.idGrupo();
        prepararDocentes(List.of(delPeriodoActual, delPeriodoViejo));
        when(grupos.getResultList()).thenReturn(List.<Object[]>of(
                new Object[]{grupoActual, 3, 30, PERIODO, "2026-2"},
                new Object[]{grupoViejo, 4, 30, periodoViejo, "2026-1"}));

        final List<AsignaturaDocenteProjection> resultado = repository.consultarAsignaturasDocente(DOCENTE);

        assertEquals(List.of("2026-2", "2026-1"), resultado.stream().map(AsignaturaDocenteProjection::nombrePeriodoAcademico).toList());
        assertEquals(List.of(PERIODO, periodoViejo), resultado.stream().map(AsignaturaDocenteProjection::idPeriodoAcademico).toList());
    }

    @Test
    void E2E_H56_el_nombre_del_docente_titular_viene_de_uv_docente() {
        final UvDocenteEntity fila = fila(null);
        when(fila.nombreCompleto()).thenReturn("Adriana Vargas");
        prepararDocentes(List.of(fila));

        assertEquals("Adriana Vargas", repository.consultarAsignaturasDocente(DOCENTE).getFirst().nombreDocente());
    }

    @Test
    void T_APP04_02_sin_grupo_no_consulta_conteo_y_no_inventa_matriculas() {
        final UvDocenteEntity fila = fila(null);
        when(fila.idGrupo()).thenReturn(null);
        prepararDocentes(List.of(fila));

        final AsignaturaDocenteProjection resultado = repository.consultarAsignaturasDocente(DOCENTE).getFirst();

        assertNull(resultado.estudiantesActivos());
        assertNull(resultado.capacidadMaximaPermitida());
        verify(entityManager, never()).createQuery(AsignaturaDocenteJpaRepository.HQL_ESTUDIANTES_ACTIVOS,
                Object[].class);
    }

    @Test
    void T_APP04_03_sin_filas_no_consulta_programas_ni_grupos() {
        prepararDocentes(List.of());

        assertEquals(List.of(), repository.consultarAsignaturasDocente(DOCENTE));
        verify(entityManager, never()).createQuery(AsignaturaDocenteJpaRepository.HQL_ESTUDIANTES_ACTIVOS,
                Object[].class);
        verify(entityManager, never()).createQuery(AsignaturaDocenteJpaRepository.HQL_PROGRAMAS,
                UvProgramaEntity.class);
    }

    private void prepararDocentes(final List<UvDocenteEntity> filas) {
        when(entityManager.createQuery(AsignaturaDocenteJpaRepository.HQL_POR_DOCENTE, UvDocenteEntity.class))
                .thenReturn(docentes);
        when(docentes.setParameter(anyString(), any())).thenReturn(docentes);
        when(docentes.getResultList()).thenReturn(filas);
        when(entityManager.createQuery(AsignaturaDocenteJpaRepository.HQL_ESTUDIANTES_ACTIVOS, Object[].class))
                .thenReturn(grupos);
        when(grupos.setParameter(anyString(), any())).thenReturn(grupos);
        when(grupos.getResultList()).thenReturn(List.of());
    }

    private static UvDocenteEntity fila(final UUID idPrograma) {
        final UvDocenteEntity fila = mock(UvDocenteEntity.class);
        when(fila.idAsignatura()).thenReturn(UUID.randomUUID());
        when(fila.nombreAsignatura()).thenReturn("Calculo");
        when(fila.idGrupo()).thenReturn(UUID.randomUUID());
        when(fila.nombreGrupo()).thenReturn("G1");
        when(fila.idPrograma()).thenReturn(idPrograma);
        when(fila.nombrePrograma()).thenReturn(idPrograma == null ? null : "Sistemas");
        return fila;
    }
}
