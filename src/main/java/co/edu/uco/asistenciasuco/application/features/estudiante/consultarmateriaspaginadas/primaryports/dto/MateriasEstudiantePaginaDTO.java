package co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.primaryports.dto;

import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmaterias.primaryports.dto.MateriaEstudianteDTO;

import java.util.List;

/** Una pagina de materias (mismo item que {@code GET /estudiante/materias}, con codigo y docente) y el total que cumple la busqueda. */
public record MateriasEstudiantePaginaDTO(List<MateriaEstudianteDTO> materias, long totalRegistros) {
}
