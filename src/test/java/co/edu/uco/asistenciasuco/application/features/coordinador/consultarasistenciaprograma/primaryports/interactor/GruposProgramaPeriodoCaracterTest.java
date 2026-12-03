package co.edu.uco.asistenciasuco.application.features.coordinador.consultarasistenciaprograma.primaryports.interactor;

import co.edu.uco.asistenciasuco.application.features.coordinador.consultarasistenciaprograma.usecase.ConsultarAsistenciaProgramaUseCase;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.AsistenciaProgramaQueryPort.GrupoProgramaProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.AsistenciaProgramaQueryPort.Pagina;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * E2E H-32 / H-33: el listado de grupos del coordinador dice de que periodo es cada grupo y filtra por el caracter de la asignatura;
 * ambos datos se resuelven en la base y el interactor solo los propaga.
 */
@DisplayName("H-32/H-33 - periodo y caracter en los grupos del coordinador")
class GruposProgramaPeriodoCaracterTest {

    private static final UUID USUARIO = UUID.randomUUID();

    private final ConsultarAsistenciaProgramaUseCase useCase = mock(ConsultarAsistenciaProgramaUseCase.class);
    private final ConsultarAsistenciaProgramaInteractor interactor = new ConsultarAsistenciaProgramaInteractor(useCase);

    @Test
    void el_periodo_del_grupo_llega_al_dto_y_el_caracter_viaja_al_caso_de_uso() {
        final UUID periodo = UUID.randomUUID();
        final var conPeriodo = new GrupoProgramaProjection(UUID.randomUUID(), 1, "G1", UUID.randomUUID(), "Calculo",
                UUID.randomUUID(), 30, 10, 20, true, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 12, 15), List.of(), null,
                null, false, null, periodo, "2026-2");
        when(useCase.consultarGrupos(USUARIO, periodo, "calc", "OPT", 2, 5)).thenReturn(new Pagina<>(List.of(conPeriodo), 11));

        final var pagina = interactor.consultarGrupos(USUARIO, periodo, "calc", "OPT", 2, 5);

        assertEquals(11, pagina.total());
        assertEquals(periodo, pagina.elementos().getFirst().idPeriodoAcademico());
        assertEquals("2026-2", pagina.elementos().getFirst().nombrePeriodoAcademico());
    }

    @Test
    void la_forma_previa_deja_el_periodo_nulo() {
        final var previo = new GrupoProgramaProjection(UUID.randomUUID(), 1, "G1", UUID.randomUUID(), "Calculo",
                UUID.randomUUID(), 30, 20, 10, true, LocalDate.of(2026, 1, 20), LocalDate.of(2026, 6, 5), List.of(), null,
                null, false, "Ana Perez");

        assertNull(previo.idPeriodoAcademico());
        assertNull(previo.nombrePeriodoAcademico());
        assertEquals("Ana Perez", previo.nombreDocente());
    }
}
