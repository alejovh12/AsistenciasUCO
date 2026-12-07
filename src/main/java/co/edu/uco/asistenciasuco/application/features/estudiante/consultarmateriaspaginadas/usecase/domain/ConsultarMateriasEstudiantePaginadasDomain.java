package co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.usecase.domain;

import co.edu.uco.asistenciasuco.application.exception.catalog.MensajeUsuarioErrorCode;
import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;

import java.util.UUID;

/**
 * Criterios normalizados: pagina 1 y tamano 10 por omision (como ConsultaPaginadaRules) (el controlador ya rechazo con 400 PAG_001 los valores fuera de rango);
 * {@code busqueda} se recorta y pasa a nulo si queda vacia.
 */
public record ConsultarMateriasEstudiantePaginadasDomain(UUID actorUsuarioId, String busqueda, int pagina, int tamano) {

    public static final int PAGINA_PREDETERMINADA = 1;
    public static final int TAMANO_PREDETERMINADO = 10;

    public static ConsultarMateriasEstudiantePaginadasDomain of(final UUID actorUsuarioId, final String busqueda, final Integer pagina,
                                                                final Integer tamano) {
        if (actorUsuarioId == null) {
            throw new ValidationException(MensajeUsuarioErrorCode.VAL_APP_008);
        }
        final String busquedaNormalizada = busqueda == null || busqueda.isBlank() ? null : busqueda.trim();
        return new ConsultarMateriasEstudiantePaginadasDomain(actorUsuarioId, busquedaNormalizada,
                pagina == null ? PAGINA_PREDETERMINADA : pagina, tamano == null ? TAMANO_PREDETERMINADO : tamano);
    }
}
