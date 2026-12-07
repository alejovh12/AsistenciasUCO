package co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.usecase.domain;

import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmaterias.usecase.domain.MateriaEstudianteDomain;

import java.util.List;

public record MateriasEstudiantePaginaDomain(List<MateriaEstudianteDomain> materias, long totalRegistros) {
}
