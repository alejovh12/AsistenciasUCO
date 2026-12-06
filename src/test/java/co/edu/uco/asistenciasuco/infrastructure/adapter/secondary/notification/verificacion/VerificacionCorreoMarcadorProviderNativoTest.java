package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.notification.verificacion;

import co.edu.uco.asistenciasuco.application.exception.business.ConflictException;
import co.edu.uco.asistenciasuco.application.secondaryports.notification.Notificacion;
import co.edu.uco.asistenciasuco.crosscutting.exception.catalog.CommonErrorCode;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.notification.outbox.NotificacionNoEntregableException;
import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** TD-007, revision: un conflicto de origen nativo es reintentable; solo el conflicto de negocio es fallo definitivo. */
class VerificacionCorreoMarcadorProviderNativoTest {

    private static final UUID USUARIO = UUID.fromString("93641bab-e3cd-485c-b275-47e7b731e18c");

    @Test
    void el_conflicto_de_origen_nativo_no_marca_el_aviso_como_no_entregable() {
        final ConflictException nativo = new ConflictException(CommonErrorCode.ERR_DB_CONFLICTO_NATIVO);
        final var provider = new VerificacionCorreoMarcadorProvider((id, hash) -> {
            throw nativo;
        }, "https://asistencia.uco.edu.co", new SecureRandom());

        assertSame(nativo, assertThrows(ConflictException.class,
                () -> provider.resolver(Notificacion.TIPO_VERIFICACION_CORREO, List.of(USUARIO))));
    }

    @Test
    void el_conflicto_de_negocio_sigue_siendo_fallo_definitivo() {
        final var provider = new VerificacionCorreoMarcadorProvider((id, hash) -> {
            throw new ConflictException("ya verificado");
        }, "https://asistencia.uco.edu.co", new SecureRandom());

        assertThrows(NotificacionNoEntregableException.class,
                () -> provider.resolver(Notificacion.TIPO_VERIFICACION_CORREO, List.of(USUARIO)));
    }
}
