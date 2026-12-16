package co.edu.uco.asistenciasuco.application.features.coordinador.asignaturaplan.primaryports.interactor;

import co.edu.uco.asistenciasuco.application.features.coordinador.asignaturaplan.usecase.AsignaturaPlanUseCase;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.*;
import org.junit.jupiter.api.Test;

import co.edu.uco.asistenciasuco.application.secondaryports.repository.projection.FranjaHorarioRepositoryProjection;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** CULM-001 B2NM: el interactor mapea proyecciones a los DTO del contrato (campos propios, nunca listas dentro de nombrePrograma). */
class AsignaturaPlanConsultasInteractorTest {

    private final AsignaturaPlanUseCase useCase = mock(AsignaturaPlanUseCase.class);
    private final AsignaturaPlanInteractor interactor = new AsignaturaPlanInteractor(useCase);
    private final UUID u = UUID.randomUUID();
    private final UUID id = UUID.randomUUID();

    @Test
    void malla_y_asignaturas_del_coordinador_mapean_cada_campo() {
        final var fila = new AsignaturaPlanProjection(id, "MAT1", "Calculo", 3, id, "Ciencias", id, "Basico", id, 2024, id, "Sistemas",
                id, 2, "S2", "OPT", "Optativa", true, true, true);
        when(useCase.consultarMalla(u, id, 2, "OPT", null, 1, 20)).thenReturn(new PaginaAsignaturasPlanProjection(List.of(fila), 9));
        when(useCase.consultarAsignaturasCoordinador(u, id, null, null, null, 1, 20)).thenReturn(new PaginaAsignaturasPlanProjection(List.of(fila), 9));

        for (final var pagina : List.of(interactor.consultarMalla(u, id, 2, "OPT", null, 1, 20),
                interactor.consultarAsignaturasCoordinador(u, id, null, null, null, 1, 20))) {
            final var dto = pagina.elementos().getFirst();
            assertEquals(9, pagina.total());
            assertEquals("MAT1", dto.codigo());
            assertEquals("Sistemas", dto.nombrePrograma());
            assertEquals(2024, dto.inpPlanEstudio());
            assertEquals("OPT", dto.codigoCaracter());
            assertEquals("Optativa", dto.nombreCaracter());
            assertEquals(2, dto.numeroSemestre());
            assertTrue(dto.compartida());
            assertTrue(dto.estaActivoVinculo());
        }
    }

    @Test
    void planes_mapea_totales_y_estado() {
        when(useCase.consultarPlanes(u, id, true, 1, 20)).thenReturn(new PaginaPlanesEstudioProjection(
                List.of(new PlanEstudioProjection(id, id, "Sistemas", "2024", true, "Activo", null, 10, 40, 120)), 1));

        final var plan = interactor.consultarPlanes(u, id, true, 1, 20).elementos().getFirst();

        assertEquals("Sistemas", plan.nombrePrograma());
        assertEquals("Activo", plan.estaActivoTextoPlanEstudio());
        assertEquals(10, plan.totalSemestres());
        assertEquals(40, plan.totalAsignaturas());
        assertEquals(120, plan.totalCreditos());
    }

    @Test
    void grupos_de_facultad_exponen_programas_como_lista_propia() {
        when(useCase.consultarGruposFacultad(u, null, null, null, 1, 20)).thenReturn(new PaginaGruposFacultadProjection(
                List.of(new GrupoFacultadProjection(id, 931001, "G1", id, id, "Calculo", id, 30, 12, 18, true, List.of("Sistemas", "Industrial"), List.of())), 1));

        final var grupo = interactor.consultarGruposFacultad(u, null, null, null, 1, 20).elementos().getFirst();

        assertEquals(List.of("Sistemas", "Industrial"), grupo.programas());
        assertEquals(931001, grupo.codigo());
        assertEquals(18, grupo.cuposDisponibles());
        assertTrue(grupo.grupoEstaHablitado());
    }

    @Test
    void N07_grupo_de_facultad_expone_su_horario_en_hh_mm() {
        final var franja = new FranjaHorarioRepositoryProjection(id, "LU", "Lunes", LocalTime.of(8, 0), LocalTime.of(10, 0));
        when(useCase.consultarGrupoFacultad(u, id)).thenReturn(
                new GrupoFacultadProjection(id, 1, "G1", id, id, "Calculo", id, 30, 12, 18, true, List.of("Sistemas"), List.of(franja)));

        final var grupo = interactor.consultarGrupoFacultad(u, id);

        assertEquals(1, grupo.franjas().size());
        assertEquals("LU", grupo.franjas().getFirst().codigoDia());
        assertEquals("Lunes", grupo.franjas().getFirst().nombreDia());
        assertEquals("08:00", grupo.franjas().getFirst().horaInicio());
        assertEquals("10:00", grupo.franjas().getFirst().horaFin());
    }
}
