package co.edu.uco.asistenciasuco.application.features.tomaasistencia.common;

import co.edu.uco.asistenciasuco.application.features.asistencia.common.PaginaResultado;

import java.util.Objects;

/** PAG-SERVIDOR lote 6: pagina filtrada de la toma y los conteos de toda la toma. */
public record AsistenciasTomaFiltradas(PaginaResultado<AsistenciaTomaFiltradaFila> pagina, ConteosToma conteos) {

    public AsistenciasTomaFiltradas {
        Objects.requireNonNull(pagina, "La pagina de la toma es obligatoria.");
        conteos = conteos == null ? ConteosToma.VACIOS : conteos;
    }
}
