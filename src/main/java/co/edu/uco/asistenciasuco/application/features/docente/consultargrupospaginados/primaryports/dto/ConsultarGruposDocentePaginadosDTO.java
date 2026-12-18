package co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.primaryports.dto;

import java.util.UUID;

/**
 * Entrada: el docente se identifica solo por el usuario autenticado; {@code busqueda} (texto libre), {@code idTipoPrograma}
 * (nivel formativo), {@code idGrupo} (solo ese grupo propio), {@code soloPeriodoVigente} (N-04: inicio del docente, solo el periodo
 * vigente; nulo = todos) y la paginacion son opcionales.
 */
public record ConsultarGruposDocentePaginadosDTO(UUID actorUsuarioId, String busqueda, UUID idTipoPrograma, UUID idGrupo,
                                                 Boolean soloPeriodoVigente, Integer pagina, Integer tamano) {
}
