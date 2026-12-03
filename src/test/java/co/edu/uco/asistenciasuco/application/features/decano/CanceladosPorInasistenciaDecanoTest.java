package co.edu.uco.asistenciasuco.application.features.decano;

import co.edu.uco.asistenciasuco.application.features.decano.consultarcomparativaprogramas.primaryports.dto.ComparativaProgramaDTO;
import co.edu.uco.asistenciasuco.application.features.decano.consultarcomparativaprogramas.primaryports.mapper.ConsultarComparativaProgramasMapper;
import co.edu.uco.asistenciasuco.application.features.decano.consultarcomparativaprogramas.usecase.domain.ComparativaProgramaDomain;
import co.edu.uco.asistenciasuco.application.features.decano.consultarcomparativaprogramas.usecase.domain.ConsultarComparativaProgramasDomain;
import co.edu.uco.asistenciasuco.application.features.decano.consultarcomparativaprogramas.usecase.impl.ConsultarComparativaProgramasUseCaseImpl;
import co.edu.uco.asistenciasuco.application.features.decano.consultarkpisdecano.primaryports.dto.KpisDecanoDTO;
import co.edu.uco.asistenciasuco.application.features.decano.consultarkpisdecano.primaryports.mapper.ConsultarKpisDecanoMapper;
import co.edu.uco.asistenciasuco.application.features.decano.consultarkpisdecano.usecase.domain.ConsultarKpisDecanoDomain;
import co.edu.uco.asistenciasuco.application.features.decano.consultarkpisdecano.usecase.domain.KpisDecanoDomain;
import co.edu.uco.asistenciasuco.application.features.decano.consultarkpisdecano.usecase.impl.ConsultarKpisDecanoUseCaseImpl;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.DecanoIndicadoresQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.ComparativaProgramaProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.KpisDecanoProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.security.InstitutionalScopePort;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * E2E H-17: la DB cuenta aparte los estudiantes cancelados por inasistencia (columna final {@code estudiantesCanceladosInasistencia} de los
 * KPIs y de la comparativa del decano); el backend la entrega sin recalcular. Las formas previas de los registros quedan en cero.
 */
class CanceladosPorInasistenciaDecanoTest {

    private static final UUID ACTOR = UUID.randomUUID();
    private static final UUID FACULTAD = UUID.randomUUID();
    private static final BigDecimal DIEZ = new BigDecimal("10.00");

    private final InstitutionalScopePort scope = mock(InstitutionalScopePort.class);
    private final DecanoIndicadoresQueryPort port = mock(DecanoIndicadoresQueryPort.class);

    @Test
    void los_kpis_propagan_los_cancelados_por_inasistencia_hasta_el_dto() {
        when(scope.findFacultadIdByDecanoUsuario(ACTOR)).thenReturn(Optional.of(FACULTAD));
        when(port.consultarKpis(ACTOR, null)).thenReturn(new KpisDecanoProjection(FACULTAD, "F", null, null, 1, 2, 1, 1, 0,
                DIEZ, 3, 1, DIEZ, DIEZ, 1, 40, 2, DIEZ, DIEZ, DIEZ, 7, DIEZ, DIEZ, 0, 0, DIEZ, 4));

        final KpisDecanoDomain domain = new ConsultarKpisDecanoUseCaseImpl(scope, port).execute(new ConsultarKpisDecanoDomain(ACTOR, null));
        final KpisDecanoDTO dto = ConsultarKpisDecanoMapper.toDto(domain);

        assertEquals(4, domain.estudiantesCanceladosInasistencia());
        assertEquals(4, dto.estudiantesCanceladosInasistencia());
    }

    @Test
    void la_comparativa_propaga_los_cancelados_por_inasistencia_hasta_el_dto() {
        when(scope.findFacultadIdByDecanoUsuario(ACTOR)).thenReturn(Optional.of(FACULTAD));
        when(port.consultarComparativa(ACTOR, null)).thenReturn(List.of(new ComparativaProgramaProjection(UUID.randomUUID(), "P", true, 5, 1, 2,
                DIEZ, 33, 5, DIEZ, DIEZ, DIEZ, DIEZ, 3)));

        final List<ComparativaProgramaDomain> domains = new ConsultarComparativaProgramasUseCaseImpl(scope, port)
                .execute(new ConsultarComparativaProgramasDomain(ACTOR, null));
        final ComparativaProgramaDTO dto = ConsultarComparativaProgramasMapper.toDto(domains).getFirst();

        assertEquals(3, domains.getFirst().estudiantesCanceladosInasistencia());
        assertEquals(3, dto.estudiantesCanceladosInasistencia());
    }

    @Test
    void las_formas_previas_de_los_kpis_dejan_los_cancelados_en_cero() {
        final UUID periodo = UUID.randomUUID();
        // 26 argumentos (previa a H-17)
        assertEquals(0, new KpisDecanoProjection(FACULTAD, "F", periodo, "P", 1, 2, 1, 1, 0, DIEZ, 3, 1, DIEZ, DIEZ, 1, 40, 2, DIEZ, DIEZ, DIEZ, 7,
                DIEZ, DIEZ, 1, 2, DIEZ).estudiantesCanceladosInasistencia());
        assertEquals(0, new KpisDecanoDomain(FACULTAD, "F", periodo, "P", 1, 2, 1, 1, 0, DIEZ, 3, 1, DIEZ, DIEZ, 1, 40, 2, DIEZ, DIEZ, DIEZ, 7,
                DIEZ, DIEZ, 1, 2, DIEZ).estudiantesCanceladosInasistencia());
        assertEquals(0, new KpisDecanoDTO(FACULTAD, "F", periodo, "P", 1, 2, 1, 1, 0, DIEZ, 3, 1, DIEZ, DIEZ, 1, 40, 2, DIEZ, DIEZ, DIEZ, 7,
                DIEZ, DIEZ, 1, 2, DIEZ).estudiantesCanceladosInasistencia());
        // 25 argumentos (previa a BD-7) y 20 argumentos (previa a CULM-001 B.2)
        assertEquals(0, new KpisDecanoProjection(FACULTAD, "F", periodo, "P", 1, 2, 1, 1, 0, DIEZ, 3, 1, DIEZ, DIEZ, 1, 40, 2, DIEZ, DIEZ, DIEZ, 7,
                DIEZ, DIEZ, 1, 2).estudiantesCanceladosInasistencia());
        assertNull(new KpisDecanoDomain(FACULTAD, "F", periodo, "P", 1, 2, 1, 1, 0, DIEZ, 3, 1, DIEZ, DIEZ, 1, 40, 2, DIEZ, DIEZ, DIEZ).horasPeriodo());
        assertEquals(0, new KpisDecanoDTO(FACULTAD, "F", periodo, "P", 1, 2, 1, 1, 0, DIEZ, 3, 1, DIEZ, DIEZ, 1, 40, 2, DIEZ, DIEZ, DIEZ).estudiantesCanceladosInasistencia());
        assertEquals(0, new KpisDecanoProjection(FACULTAD, "F", periodo, "P", 1, 2, 1, 1, 0, DIEZ, 3, 1, DIEZ, DIEZ, 1, 40, 2, DIEZ, DIEZ, DIEZ).estudiantesCanceladosInasistencia());
        assertEquals(0, new KpisDecanoDomain(FACULTAD, "F", periodo, "P", 1, 2, 1, 1, 0, DIEZ, 3, 1, DIEZ, DIEZ, 1, 40, 2, DIEZ, DIEZ, DIEZ, 7,
                DIEZ, DIEZ, 1, 2).estudiantesCanceladosInasistencia());
        assertEquals(0, new KpisDecanoDTO(FACULTAD, "F", periodo, "P", 1, 2, 1, 1, 0, DIEZ, 3, 1, DIEZ, DIEZ, 1, 40, 2, DIEZ, DIEZ, DIEZ, 7,
                DIEZ, DIEZ, 1, 2).estudiantesCanceladosInasistencia());
    }

    @Test
    void las_formas_previas_de_la_comparativa_dejan_los_cancelados_en_cero() {
        final UUID programa = UUID.randomUUID();
        // 13 argumentos (previa a H-17) y 12 argumentos (previa a BD-7)
        assertEquals(0, new ComparativaProgramaProjection(programa, "P", true, 5, 1, 2, DIEZ, 33, 5, DIEZ, DIEZ, DIEZ, DIEZ).estudiantesCanceladosInasistencia());
        assertEquals(0, new ComparativaProgramaDomain(programa, "P", true, 5, 1, 2, DIEZ, 33, 5, DIEZ, DIEZ, DIEZ, DIEZ).estudiantesCanceladosInasistencia());
        assertEquals(0, new ComparativaProgramaDTO(programa, "P", true, 5, 1, 2, DIEZ, 33, 5, DIEZ, DIEZ, DIEZ, DIEZ).estudiantesCanceladosInasistencia());
        assertNull(new ComparativaProgramaProjection(programa, "P", true, 5, 1, 2, DIEZ, 33, 5, DIEZ, DIEZ, DIEZ).horasPeriodo());
        assertNull(new ComparativaProgramaDomain(programa, "P", true, 5, 1, 2, DIEZ, 33, 5, DIEZ, DIEZ, DIEZ).horasPeriodo());
        assertNull(new ComparativaProgramaDTO(programa, "P", true, 5, 1, 2, DIEZ, 33, 5, DIEZ, DIEZ, DIEZ).horasPeriodo());
    }
}
