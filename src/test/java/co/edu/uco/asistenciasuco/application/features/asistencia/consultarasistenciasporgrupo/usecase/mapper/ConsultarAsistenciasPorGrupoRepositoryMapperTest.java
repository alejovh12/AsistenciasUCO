package co.edu.uco.asistenciasuco.application.features.asistencia.consultarasistenciasporgrupo.usecase.mapper;

import co.edu.uco.asistenciasuco.application.features.asistencia.consultarasistenciasporgrupo.usecase.domain.ConsultarAsistenciasPorGrupoDomain;
import co.edu.uco.asistenciasuco.application.features.asistencia.consultarasistenciasporgrupo.usecase.entity.AsistenciaConsultadaEntity;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.dto.ConsultarAsistenciasPorGrupoRepositoryDTO;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.projection.AsistenciaRepositoryProjection;
import co.edu.uco.asistenciasuco.crosscutting.exception.CrosscuttingException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsultarAsistenciasPorGrupoRepositoryMapperTest {

    @Test
    void toRepositoryDTO_con_dominio_nulo_lanza_excepcion() {
        assertThrows(CrosscuttingException.class, () -> ConsultarAsistenciasPorGrupoRepositoryMapper.toRepositoryDTO(null));
    }

    @Test
    void toRepositoryDTO_con_dominio_valido_mapea_grupo_y_sesion() {
        final UUID grupo = UUID.randomUUID();
        final UUID sesion = UUID.randomUUID();
        final ConsultarAsistenciasPorGrupoDomain domain = new ConsultarAsistenciasPorGrupoDomain(grupo, sesion, UUID.randomUUID());

        final ConsultarAsistenciasPorGrupoRepositoryDTO dto = ConsultarAsistenciasPorGrupoRepositoryMapper.toRepositoryDTO(domain);

        assertEquals(grupo, dto.getGrupo());
        assertEquals(sesion, dto.getSesion());
    }

    @Test
    void toUseCaseEntities_con_lista_nula_retorna_lista_vacia() {
        assertTrue(ConsultarAsistenciasPorGrupoRepositoryMapper.toUseCaseEntities(null).isEmpty());
    }

    @Test
    void toUseCaseEntities_mapea_proyeccion_completa() {
        final AsistenciaRepositoryProjection projection = new AsistenciaRepositoryProjection(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), true, "EX", "A tiempo");

        final List<AsistenciaConsultadaEntity> resultado =
                ConsultarAsistenciasPorGrupoRepositoryMapper.toUseCaseEntities(List.of(projection));

        assertEquals(1, resultado.size());
        assertEquals(projection.getAsistencia(), resultado.getFirst().getAsistencia());
        assertTrue(resultado.getFirst().isPresente());
        assertEquals("EX", resultado.getFirst().getEstado());
    }

    /** TD-045: CPI y CPVP son estados historicos de matricula en RazonCausa; una fila asi no tumba el listado completo. */
    @Test
    void toUseCaseEntities_omite_las_filas_con_codigos_historicos_de_matricula_y_conserva_el_resto() {
        final UUID grupo = UUID.randomUUID();
        final UUID sesion = UUID.randomUUID();
        final AsistenciaRepositoryProjection valida = new AsistenciaRepositoryProjection(
                UUID.randomUUID(), UUID.randomUUID(), grupo, sesion, true, "AN", "");
        final AsistenciaRepositoryProjection cpi = new AsistenciaRepositoryProjection(
                UUID.randomUUID(), UUID.randomUUID(), grupo, sesion, false, "CPI", "");
        final AsistenciaRepositoryProjection cpvp = new AsistenciaRepositoryProjection(
                UUID.randomUUID(), UUID.randomUUID(), grupo, sesion, false, " cpvp ", "");

        final List<AsistenciaConsultadaEntity> resultado =
                ConsultarAsistenciasPorGrupoRepositoryMapper.toUseCaseEntities(List.of(cpi, valida, cpvp));

        assertEquals(1, resultado.size());
        assertEquals(valida.getAsistencia(), resultado.getFirst().getAsistencia());
    }

    /** TD-045: lo que no es un historico documentado sigue fallando cerrado (DR-006): no se relaja la lectura por suposicion. */
    @Test
    void toUseCaseEntities_sigue_fallando_cerrado_con_un_estado_desconocido() {
        final AsistenciaRepositoryProjection desconocida = new AsistenciaRepositoryProjection(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), false, "XYZ", "");

        assertThrows(co.edu.uco.asistenciasuco.application.exception.validation.ValidationException.class,
                () -> ConsultarAsistenciasPorGrupoRepositoryMapper.toUseCaseEntities(List.of(desconocida)));
    }
}
