package co.edu.uco.asistenciasuco.application.features.decano.consultarcomparativaprogramas.primaryports.interactor;

import co.edu.uco.asistenciasuco.application.features.common.dto.PaginaEnMemoriaDTO;
import co.edu.uco.asistenciasuco.application.features.decano.consultarcomparativaprogramas.primaryports.ConsultarComparativaProgramasInputPort;
import co.edu.uco.asistenciasuco.application.features.decano.consultarcomparativaprogramas.primaryports.ConsultarComparativaProgramasPaginadaInputPort;
import co.edu.uco.asistenciasuco.application.features.decano.consultarcomparativaprogramas.primaryports.dto.ComparativaProgramaDTO;
import co.edu.uco.asistenciasuco.application.features.decano.consultarcomparativaprogramas.primaryports.dto.ConsultarComparativaProgramasDTO;
import java.util.Objects;

/**
 * PAG-SERVIDOR lote 5: pagina en el servidor la comparativa completa (agregado por programa, acotado y cacheado; el SP no pagina
 * por diseno, D6). Reusa el puerto de la comparativa, asi que la cache, el ambito y las reglas son los mismos.
 */
public class ConsultarComparativaProgramasPaginadaInteractor implements ConsultarComparativaProgramasPaginadaInputPort {

    private final ConsultarComparativaProgramasInputPort comparativa;

    public ConsultarComparativaProgramasPaginadaInteractor(final ConsultarComparativaProgramasInputPort comparativa) {
        this.comparativa = Objects.requireNonNull(comparativa, "ConsultarComparativaProgramasInputPort es obligatorio.");
    }

    @Override
    public PaginaEnMemoriaDTO<ComparativaProgramaDTO> execute(final ConsultarComparativaProgramasDTO dto, final int pagina, final int tamano) {
        return PaginaEnMemoriaDTO.de(comparativa.execute(dto), pagina, tamano);
    }
}
