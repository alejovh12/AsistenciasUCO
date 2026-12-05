package co.edu.uco.asistenciasuco.infrastructure.config.wiring;

import co.edu.uco.asistenciasuco.application.secondaryports.catalog.ParameterCatalogPort;
import org.springframework.beans.factory.ObjectProvider;
import co.edu.uco.asistenciasuco.application.features.archivo.descargararchivo.primaryports.DescargarArchivoInputPort;
import co.edu.uco.asistenciasuco.application.features.archivo.descargararchivo.primaryports.interactor.DescargarArchivoInteractor;
import co.edu.uco.asistenciasuco.application.features.archivo.descargararchivo.usecase.DescargarArchivoUseCase;
import co.edu.uco.asistenciasuco.application.features.archivo.descargararchivo.usecase.impl.DescargarArchivoUseCaseImpl;
import co.edu.uco.asistenciasuco.application.features.archivo.subirarchivo.primaryports.SubirArchivoInputPort;
import co.edu.uco.asistenciasuco.application.features.archivo.subirarchivo.primaryports.interactor.SubirArchivoInteractor;
import co.edu.uco.asistenciasuco.application.features.archivo.subirarchivo.usecase.SubirArchivoUseCase;
import co.edu.uco.asistenciasuco.application.features.archivo.subirarchivo.usecase.impl.SubirArchivoUseCaseImpl;
import co.edu.uco.asistenciasuco.application.secondaryports.malwarescan.MalwareScanPort;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.FileStoragePort;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteArchivoMetadataPort;
import co.edu.uco.asistenciasuco.application.features.archivo.depurarsoportesborrador.primaryports.DepurarSoportesBorradorInputPort;
import co.edu.uco.asistenciasuco.application.features.archivo.depurarsoportesborrador.usecase.DepurarSoportesBorradorUseCase;
import co.edu.uco.asistenciasuco.application.features.archivo.depurarsoportesborrador.usecase.impl.DepurarSoportesBorradorUseCaseImpl;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteBorradorDepuracionPort;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.scheduler.DepuracionSoportesBorradorScheduler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Configuration(proxyBeanMethods = false)
public class ArchivoWiringConfiguration {

    @Bean
    public SubirArchivoUseCase subirArchivoUseCase(
            final FileStoragePort fileStoragePort,
            final MalwareScanPort malwareScanPort,
            final SoporteArchivoMetadataPort soporteArchivoMetadataPort,
            final ObjectProvider<ParameterCatalogPort> parameterCatalogPort
    ) {
        // PAR-05: el tamano maximo del soporte sale de ARCHIVO/TAMANIO_MAXIMO_BYTES.
        return new SubirArchivoUseCaseImpl(fileStoragePort, malwareScanPort, soporteArchivoMetadataPort,
                parameterCatalogPort.getIfAvailable());
    }

    @Bean
    public SubirArchivoInputPort subirArchivoInputPort(final SubirArchivoUseCase subirArchivoUseCase) {
        return new SubirArchivoInteractor(subirArchivoUseCase);
    }

    @Bean
    public DescargarArchivoUseCase descargarArchivoUseCase(
            final FileStoragePort fileStoragePort,
            final SoporteArchivoMetadataPort soporteArchivoMetadataPort
    ) {
        return new DescargarArchivoUseCaseImpl(fileStoragePort, soporteArchivoMetadataPort);
    }

    @Bean
    public DescargarArchivoInputPort descargarArchivoInputPort(final DescargarArchivoUseCase descargarArchivoUseCase) {
        return new DescargarArchivoInteractor(descargarArchivoUseCase);
    }

    @Bean
    @ConditionalOnProperty(name = "app.archivo.depuracion-borrador.enabled", havingValue = "true", matchIfMissing = true)
    public DepurarSoportesBorradorUseCase depurarSoportesBorradorUseCase(
            final SoporteBorradorDepuracionPort soportes,
            final FileStoragePort fileStoragePort,
            @Value("${app.archivo.depuracion-borrador.maximo-por-corrida:200}") final int maximoPorCorrida
    ) {
        return new DepurarSoportesBorradorUseCaseImpl(soportes, fileStoragePort, maximoPorCorrida);
    }

    /** Job del servidor (no polling del cliente): el plazo de 7 dias vive en la BD (ARCHIVO/DIAS_DEPURACION_BORRADOR). */
    @Bean
    @ConditionalOnProperty(name = "app.archivo.depuracion-borrador.enabled", havingValue = "true", matchIfMissing = true)
    public DepuracionSoportesBorradorScheduler depuracionSoportesBorradorScheduler(
            final DepurarSoportesBorradorInputPort depurar,
            @Value("${app.archivo.depuracion-borrador.retardo-inicial:PT5M}") final Duration retardoInicial,
            @Value("${app.archivo.depuracion-borrador.tick:PT1H}") final Duration tick
    ) {
        return new DepuracionSoportesBorradorScheduler(depurar, retardoInicial, tick);
    }
}
