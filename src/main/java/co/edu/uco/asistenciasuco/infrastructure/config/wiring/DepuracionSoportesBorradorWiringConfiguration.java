package co.edu.uco.asistenciasuco.infrastructure.config.wiring;

import co.edu.uco.asistenciasuco.application.features.archivo.depurarsoportesborrador.primaryports.DepurarSoportesBorradorInputPort;
import co.edu.uco.asistenciasuco.application.features.archivo.depurarsoportesborrador.usecase.DepurarSoportesBorradorUseCase;
import co.edu.uco.asistenciasuco.application.features.archivo.depurarsoportesborrador.usecase.impl.DepurarSoportesBorradorUseCaseImpl;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.FileStoragePort;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteBorradorDepuracionPort;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteHuerfanoBorradoPort;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.scheduler.DepuracionSoportesBorradorScheduler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Composition Root de la depuracion de soportes en borrador (TD-CULM001-D-04). Aparte de {@link ArchivoWiringConfiguration} para que
 * las pruebas que solo importan la subida y descarga no necesiten el puerto de depuracion.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "app.archivo.depuracion-borrador.enabled", havingValue = "true", matchIfMissing = true)
public class DepuracionSoportesBorradorWiringConfiguration {

    private static final Logger LOGGER = LoggerFactory.getLogger(DepuracionSoportesBorradorWiringConfiguration.class);

    /** Depuracion con reintento por BD del borrado de objetos huerfanos (TD-130). Es el unico bean de este caso de uso. */
    @Bean
    public DepurarSoportesBorradorUseCase depurarSoportesBorradorUseCase(
            final SoporteBorradorDepuracionPort soportes,
            final SoporteHuerfanoBorradoPort huerfanos,
            final FileStoragePort fileStoragePort,
            @Value("${app.archivo.depuracion-borrador.maximo-por-corrida:200}") final int maximoPorCorrida
    ) {
        return new DepurarSoportesBorradorUseCaseImpl(soportes, huerfanos, fileStoragePort, acotarMaximo(maximoPorCorrida));
    }

    /** Variante sin reintento de huerfanos (contrato de TD-CULM001-D-04). No es un bean: Spring no admite {@code @Bean} sobrecargados. */
    public DepurarSoportesBorradorUseCase depurarSoportesBorradorUseCase(
            final SoporteBorradorDepuracionPort soportes,
            final FileStoragePort fileStoragePort,
            @Value("${app.archivo.depuracion-borrador.maximo-por-corrida:200}") final int maximoPorCorrida
    ) {
        return new DepurarSoportesBorradorUseCaseImpl(soportes, fileStoragePort, acotarMaximo(maximoPorCorrida));
    }

    /** Un valor fuera de 1..1000 se acota con un WARN en lugar de impedir el arranque del backend. */
    private static int acotarMaximo(final int configurado) {
        final int acotado = Math.max(1, Math.min(DepurarSoportesBorradorUseCaseImpl.MAXIMO_PERMITIDO_POR_CORRIDA, configurado));
        if (acotado != configurado) {
            LOGGER.warn("app.archivo.depuracion-borrador.maximo-por-corrida={} fuera del rango 1..{}; se usa {}.", configurado,
                    DepurarSoportesBorradorUseCaseImpl.MAXIMO_PERMITIDO_POR_CORRIDA, acotado);
        }
        return acotado;
    }

    /** Job del servidor (no polling del cliente): el plazo de 7 dias vive en la BD (ARCHIVO/DIAS_DEPURACION_BORRADOR). */
    @Bean
    public DepuracionSoportesBorradorScheduler depuracionSoportesBorradorScheduler(
            final DepurarSoportesBorradorInputPort depurar,
            @Value("${app.archivo.depuracion-borrador.retardo-inicial:PT5M}") final Duration retardoInicial,
            @Value("${app.archivo.depuracion-borrador.tick:PT1H}") final Duration tick
    ) {
        return new DepuracionSoportesBorradorScheduler(depurar, retardoInicial, tick);
    }
}
