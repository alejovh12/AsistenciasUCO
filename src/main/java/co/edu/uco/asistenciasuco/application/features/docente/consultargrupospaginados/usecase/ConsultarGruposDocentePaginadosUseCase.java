package co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.usecase;

import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.usecase.domain.ConsultarGruposDocentePaginadosDomain;
import co.edu.uco.asistenciasuco.application.features.docente.consultargrupospaginados.usecase.domain.GruposDocentePaginaDomain;

public interface ConsultarGruposDocentePaginadosUseCase {

    GruposDocentePaginaDomain execute(ConsultarGruposDocentePaginadosDomain domain);
}
