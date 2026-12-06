package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.scheduler;

import co.edu.uco.asistenciasuco.application.features.archivo.depurarsoportesborrador.primaryports.DepurarSoportesBorradorInputPort;
import co.edu.uco.asistenciasuco.application.features.archivo.depurarsoportesborrador.primaryports.DepurarSoportesBorradorInputPort.Resultado;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.Objects;

/**
 * TD-CULM001-D-04: job del SERVIDOR que depura los soportes en borrador vencidos (objeto en MinIO y marca de huerfano en la BD).
 * No es polling del cliente. Cada pasada abre su propia correlacion y nunca propaga excepciones; es idempotente entre instancias
 * porque la BD solo entrega los soportes aun no marcados y la marca se rechaza si ya no es elegible.
 */
public final class DepuracionSoportesBorradorScheduler extends AbstractDaemonScheduler {

    private static final Logger LOGGER = LoggerFactory.getLogger(DepuracionSoportesBorradorScheduler.class);

    private final DepurarSoportesBorradorInputPort depurar;

    public DepuracionSoportesBorradorScheduler(
            final DepurarSoportesBorradorInputPort depurar,
            final Duration retardoInicial,
            final Duration tick
    ) {
        super("depuracion-soportes-borrador", retardoInicial, tick);
        this.depurar = Objects.requireNonNull(depurar, "DepurarSoportesBorradorInputPort es obligatorio.");
    }

    /** Una pasada completa; visible para pruebas. */
    @Override
    public void ejecutarPasada() {
        ejecutarConCorrelacion(() -> {
            final Resultado resultado = depurar.execute();
            if (resultado.vencidos() > 0 || resultado.huerfanosPendientes() > 0) {
                LOGGER.info("Depuracion de soportes borrador: vencidos={}, depurados={}, fallidos={}, huerfanosPendientes={}, huerfanosBorrados={}, huerfanosFallidos={}",
                        resultado.vencidos(), resultado.depurados(), resultado.fallidos(),
                        resultado.huerfanosPendientes(), resultado.huerfanosBorrados(), resultado.huerfanosFallidos());
            }
        }, exception -> LOGGER.error("Fallo la pasada de depuracion de soportes borrador: {}", exception.getClass().getSimpleName()));
    }
}
