package co.edu.uco.asistenciasuco.application.features.tipoidentificacion.consultartiposidentificacion.primaryports.mapper;

import co.edu.uco.asistenciasuco.application.features.tipoidentificacion.consultartiposidentificacion.primaryports.dto.TipoIdentificacionDTO;
import co.edu.uco.asistenciasuco.application.features.tipoidentificacion.domain.TipoIdentificacionDomain;
import co.edu.uco.asistenciasuco.crosscutting.util.ObjectHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * Mapper para convertir entre modelos internos del caso de uso y DTOs.
 */
public final class ConsultarTiposIdentificacionMapper {

    private ConsultarTiposIdentificacionMapper() {
    }

    public static List<TipoIdentificacionDTO> toDTOs(final List<TipoIdentificacionDomain> domains) {
        if (ObjectHelper.isNull(domains)) {
            return List.of();
        }

        final List<TipoIdentificacionDTO> resultado = new ArrayList<>();

        for (final TipoIdentificacionDomain domain : domains) {
            final TipoIdentificacionDTO dto = new TipoIdentificacionDTO(
                    domain.getId(),
                    domain.getTipoIdentificacion(),
                    domain.getNombre()
            );
            dto.setAdmiteLetras(domain.getRegla().admiteLetras());
            dto.setLongitudMinima(domain.getRegla().longitudMinima());
            dto.setLongitudMaxima(domain.getRegla().longitudMaxima());
            resultado.add(dto);
        }

        return resultado;
    }
}
