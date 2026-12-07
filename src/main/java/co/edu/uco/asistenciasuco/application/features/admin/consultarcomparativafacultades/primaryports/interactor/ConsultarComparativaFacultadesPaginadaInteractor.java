package co.edu.uco.asistenciasuco.application.features.admin.consultarcomparativafacultades.primaryports.interactor;

import co.edu.uco.asistenciasuco.application.features.admin.consultarcomparativafacultades.primaryports.ConsultarComparativaFacultadesInputPort;
import co.edu.uco.asistenciasuco.application.features.admin.consultarcomparativafacultades.primaryports.ConsultarComparativaFacultadesPaginadaInputPort;
import co.edu.uco.asistenciasuco.application.features.admin.consultarcomparativafacultades.primaryports.dto.ComparativaFacultadDTO;
import co.edu.uco.asistenciasuco.application.features.admin.consultarcomparativafacultades.primaryports.dto.ConsultarComparativaFacultadesDTO;
import co.edu.uco.asistenciasuco.application.features.common.dto.PaginaEnMemoriaDTO;
import java.util.Objects;

/**
 * PAG-SERVIDOR lote 5: pagina en el servidor la comparativa completa (agregado por facultad, acotado y cacheado; el SP no pagina
 * por diseno, D6). Reusa el puerto de la comparativa, asi que la cache, el ambito y las reglas son los mismos.
 */
public class ConsultarComparativaFacultadesPaginadaInteractor implements ConsultarComparativaFacultadesPaginadaInputPort {

    private final ConsultarComparativaFacultadesInputPort comparativa;

    public ConsultarComparativaFacultadesPaginadaInteractor(final ConsultarComparativaFacultadesInputPort comparativa) {
        this.comparativa = Objects.requireNonNull(comparativa, "ConsultarComparativaFacultadesInputPort es obligatorio.");
    }

    @Override
    public PaginaEnMemoriaDTO<ComparativaFacultadDTO> execute(final ConsultarComparativaFacultadesDTO dto, final int pagina, final int tamano) {
        return PaginaEnMemoriaDTO.de(comparativa.execute(dto), pagina, tamano);
    }
}
