package co.edu.uco.asistenciasuco.application.features.identidad.sincronizarcuenta;

import co.edu.uco.asistenciasuco.application.secondaryports.identity.UsuarioSincronizacionIdentidadPort;
import org.slf4j.Logger;

import java.util.UUID;

/**
 * N2: cuando el proveedor de identidad falla despues de confirmar el alta en la BD, la operacion no puede terminar en 500 ni dejar
 * datos a medias: la BD es la fuente de verdad, el desfase {@code APROVISIONAR} queda registrado y la reconciliacion crea la cuenta.
 * Nunca lanza: registrar el desfase no puede ocultar ni revertir el alta ya confirmada.
 */
public final class DesfaseIdentidadRegistrador {

    public static final String OPERACION_APROVISIONAR = "APROVISIONAR";

    private DesfaseIdentidadRegistrador() {
    }

    public static void aprovisionamientoPendiente(
            final UsuarioSincronizacionIdentidadPort desfases,
            final UUID idUsuario,
            final Exception causa,
            final Logger logger) {
        logger.atWarn()
                .addKeyValue("eventType", "IDENTITY_PROVISIONING_PENDING")
                .addKeyValue("idUsuario", idUsuario)
                .setCause(causa)
                .log("El alta quedo confirmada en la BD; la cuenta de identidad queda pendiente de sincronizacion.");
        if (desfases == null) {
            return;
        }
        try {
            desfases.registrar(idUsuario, OPERACION_APROVISIONAR, String.valueOf(causa.getMessage()));
        } catch (final RuntimeException registro) {
            logger.atError()
                    .addKeyValue("eventType", "IDENTITY_DRIFT_REGISTRATION_FAILED")
                    .setCause(registro)
                    .log("No fue posible registrar el desfase de identidad.");
        }
    }
}
