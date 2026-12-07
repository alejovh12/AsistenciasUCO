package co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.primaryports.dto;

import java.util.UUID;

/** Entrada: el estudiante se identifica solo por el usuario autenticado; {@code busqueda} y la paginacion son opcionales. */
public record ConsultarMateriasEstudiantePaginadasDTO(UUID actorUsuarioId, String busqueda, Integer pagina, Integer tamano) {
}
