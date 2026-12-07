package co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.primaryports.dto;

import co.edu.uco.asistenciasuco.application.features.docente.consultarasignaturas.primaryports.dto.AsignaturaDocenteDTO;

import java.util.List;

/** Una pagina de grupos del docente (mismo item que {@code GET /docente/asignaturas}) y el total que cumple el filtro. */
public record GruposDocentePaginaDTO(List<AsignaturaDocenteDTO> grupos, long totalRegistros) {
}
