package co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.usecase.domain;

import co.edu.uco.asistenciasuco.application.features.docente.consultarasignaturas.usecase.domain.AsignaturaDocenteDomain;

import java.util.List;

public record GruposDocentePaginaDomain(List<AsignaturaDocenteDomain> grupos, long totalRegistros) {
}
