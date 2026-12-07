package co.edu.uco.asistenciasuco.infrastructure.config.wiring;

import co.edu.uco.asistenciasuco.application.features.sesion.recalcularsesionesfuturaszona.primaryports.RecalcularSesionesFuturasZonaInputPort;
import co.edu.uco.asistenciasuco.application.features.sesion.recalcularsesionesfuturaszona.usecase.impl.RecalcularSesionesFuturasZonaUseCaseImpl;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.SesionHorarioLocalRepositoryPort;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.scheduler.RecalculoSesionesFuturasZonaScheduler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Composition Root de UTC-ZONA-001: caso de uso y job diario que mantiene la hora local + zona de las sesiones futuras y
 * recalcula su instante UTC cuando cambian las reglas de la zona.
 */
@Configuration(proxyBeanMethods = false)
public class SesionHorarioLocalWiringConfiguration {

    @Bean
    public RecalcularSesionesFuturasZonaInputPort recalcularSesionesFuturasZonaInputPort(
            final SesionHorarioLocalRepositoryPort sesionHorarioLocalRepositoryPort
    ) {
        return new RecalcularSesionesFuturasZonaUseCaseImpl(sesionHorarioLocalRepositoryPort);
    }

    @Bean
    public RecalculoSesionesFuturasZonaScheduler recalculoSesionesFuturasZonaScheduler(
            final RecalcularSesionesFuturasZonaInputPort recalcularSesionesFuturasZonaInputPort,
            @Value("${app.sesiones.recalculo-zona.retardo-inicial:PT10M}") final Duration retardoInicial,
            @Value("${app.sesiones.recalculo-zona.tick:PT24H}") final Duration tick
    ) {
        return new RecalculoSesionesFuturasZonaScheduler(recalcularSesionesFuturasZonaInputPort, retardoInicial, tick);
    }
}
