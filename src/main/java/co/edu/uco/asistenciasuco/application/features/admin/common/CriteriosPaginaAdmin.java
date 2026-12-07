package co.edu.uco.asistenciasuco.application.features.admin.common;

import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import co.edu.uco.asistenciasuco.application.exception.catalog.MensajeUsuarioErrorCode;

import java.util.UUID;

/**
 * PAG-SERVIDOR lote 3: criterios normalizados de las listas paginadas del administrador (facultades, decanos y areas). Pagina 1 y
 * tamano 10 por omision (el controlador ya rechazo con 400 PAG_001 los valores fuera de rango); la busqueda se recorta y pasa a nulo
 * si queda vacia; el usuario ejecutor es obligatorio.
 */
public record CriteriosPaginaAdmin(UUID usuarioEjecutor, String busqueda, int pagina, int tamano) {

    public static final int PAGINA_PREDETERMINADA = 1;
    public static final int TAMANO_PREDETERMINADO = 10;

    public static CriteriosPaginaAdmin of(final UUID usuarioEjecutor, final String busqueda, final Integer pagina, final Integer tamano) {
        if (usuarioEjecutor == null) {
            throw new ValidationException(MensajeUsuarioErrorCode.VAL_APP_008);
        }
        return new CriteriosPaginaAdmin(usuarioEjecutor, busqueda == null || busqueda.isBlank() ? null : busqueda.trim(),
                pagina == null ? PAGINA_PREDETERMINADA : pagina, tamano == null ? TAMANO_PREDETERMINADO : tamano);
    }
}
