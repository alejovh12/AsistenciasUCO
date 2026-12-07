package co.edu.uco.asistenciasuco.application.features.sesion.recalcularsesionesfuturaszona.usecase.impl;

import co.edu.uco.asistenciasuco.application.features.sesion.recalcularsesionesfuturaszona.usecase.RecalcularSesionesFuturasZonaUseCase;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.SesionHorarioLocalRepositoryPort;

import java.util.Objects;

/**
 * UTC-ZONA-001: la base de datos decide que sesiones futuras recalcular (las que no tienen tomas, asistencias ni
 * cancelacion) y deja la auditoria de cada cambio; el caso de uso solo devuelve cuantas cambiaron.
 */
public final class RecalcularSesionesFuturasZonaUseCaseImpl implements RecalcularSesionesFuturasZonaUseCase {

    private final SesionHorarioLocalRepositoryPort repositorio;

    public RecalcularSesionesFuturasZonaUseCaseImpl(final SesionHorarioLocalRepositoryPort repositorio) {
        this.repositorio = Objects.requireNonNull(repositorio, "SesionHorarioLocalRepositoryPort es obligatorio.");
    }

    @Override
    public int execute() {
        return repositorio.recalcularSesionesFuturas().size();
    }
}
