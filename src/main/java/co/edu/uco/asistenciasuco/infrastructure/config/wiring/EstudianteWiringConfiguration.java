package co.edu.uco.asistenciasuco.infrastructure.config.wiring;

import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimePublisherPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.DestinatariosReclamoPort;
import org.springframework.beans.factory.ObjectProvider;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.AsistenciaRepositoryPort;
import co.edu.uco.asistenciasuco.application.features.estudiante.retirarreclamo.usecase.impl.RetirarReclamoUseCaseImpl;
import co.edu.uco.asistenciasuco.application.features.estudiante.retirarreclamo.usecase.RetirarReclamoUseCase;
import co.edu.uco.asistenciasuco.application.features.estudiante.retirarreclamo.primaryports.interactor.RetirarReclamoInteractor;
import co.edu.uco.asistenciasuco.application.features.estudiante.retirarreclamo.primaryports.RetirarReclamoInputPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.SesionProcedenciaQueryPort;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarestudianteporid.primaryports.ConsultarEstudiantePorIdInputPort;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarestudianteporid.primaryports.interactor.ConsultarEstudiantePorIdInteractor;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarestudianteporid.usecase.ConsultarEstudiantePorIdUseCase;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarestudianteporid.usecase.impl.ConsultarEstudiantePorIdUseCaseImpl;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarestudiantes.primaryports.ConsultarEstudiantesInputPort;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarestudiantes.primaryports.interactor.ConsultarEstudiantesInteractor;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarestudiantes.usecase.ConsultarEstudiantesUseCase;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarestudiantes.usecase.impl.ConsultarEstudiantesUseCaseImpl;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarhorarios.primaryports.ConsultarHorariosEstudianteInputPort;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarhorarios.primaryports.interactor.ConsultarHorariosEstudianteInteractor;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarhorarios.usecase.ConsultarHorariosEstudianteUseCase;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarhorarios.usecase.impl.ConsultarHorariosEstudianteUseCaseImpl;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmaterias.primaryports.ConsultarMateriasEstudianteInputPort;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmaterias.primaryports.interactor.ConsultarMateriasEstudianteInteractor;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmaterias.usecase.ConsultarMateriasEstudianteUseCase;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmaterias.usecase.impl.ConsultarMateriasEstudianteUseCaseImpl;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.primaryports.ConsultarMateriasEstudiantePaginadasInputPort;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.primaryports.interactor.ConsultarMateriasEstudiantePaginadasInteractor;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.usecase.ConsultarMateriasEstudiantePaginadasUseCase;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmateriaspaginadas.usecase.impl.ConsultarMateriasEstudiantePaginadasUseCaseImpl;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.ResumenAsistenciaQueryPort;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarresumenmaterias.primaryports.ConsultarResumenMateriasEstudianteInputPort;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarresumenmaterias.primaryports.interactor.ConsultarResumenMateriasEstudianteInteractor;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarresumenmaterias.usecase.ConsultarResumenMateriasEstudianteUseCase;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarresumenmaterias.usecase.impl.ConsultarResumenMateriasEstudianteUseCaseImpl;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.ResumenMateriasEstudianteQueryPort;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarsesionesmateria.primaryports.ConsultarSesionesMateriaEstudianteInputPort;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarsesionesmateria.primaryports.interactor.ConsultarSesionesMateriaEstudianteInteractor;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarsesionesmateria.usecase.ConsultarSesionesMateriaEstudianteUseCase;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarsesionesmateria.usecase.impl.ConsultarSesionesMateriaEstudianteUseCaseImpl;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.AsistenciaSesionEstudianteQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.HorarioEstudianteQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.MateriaEstudianteQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.SesionMateriaEstudianteQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.catalog.ParameterCatalogPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.SolicitudRevisionEstudianteQueryPort;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarreclamos.primaryports.ConsultarReclamosEstudianteInputPort;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarreclamos.primaryports.interactor.ConsultarReclamosEstudianteInteractor;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarreclamos.usecase.ConsultarReclamosEstudianteUseCase;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarreclamos.usecase.impl.ConsultarReclamosEstudianteUseCaseImpl;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.EstudianteRepositoryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.security.InstitutionalScopePort;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarplanestudio.primaryports.ConsultarPlanEstudioEstudianteInputPort;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarplanestudio.primaryports.interactor.ConsultarPlanEstudioEstudianteInteractor;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarplanestudio.usecase.ConsultarPlanEstudioEstudianteUseCase;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarplanestudio.usecase.impl.ConsultarPlanEstudioEstudianteUseCaseImpl;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.HorasProgramadasEstudianteQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.PlanEstudioEstudianteQueryPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Composition Root (wiring) para el feature Estudiante: ensambla UseCase + Interactor a partir
 * de los Application Ports, sin conocer ninguna tecnologia concreta.
 *
 * <p>Consolida lo que antes eran dos clases distintas ({@code EstudianteBeansConfig} y
 * {@code EstudianteFeatureConfiguration}) sin cambiar ningun bean: mismos nombres, mismos tipos,
 * mismas dependencias.</p>
 */
@Configuration(proxyBeanMethods = false)
public class EstudianteWiringConfiguration {

    @Bean
    public ConsultarEstudiantesUseCase consultarEstudiantesUseCase(
            final EstudianteRepositoryPort estudianteRepositoryPort
    ) {
        return new ConsultarEstudiantesUseCaseImpl(estudianteRepositoryPort);
    }

    @Bean
    public ConsultarEstudiantesInputPort consultarEstudiantesInputPort(
            final ConsultarEstudiantesUseCase consultarEstudiantesUseCase
    ) {
        return new ConsultarEstudiantesInteractor(consultarEstudiantesUseCase);
    }

    @Bean
    public ConsultarEstudiantePorIdUseCase consultarEstudiantePorIdUseCase(
            final EstudianteRepositoryPort estudianteRepositoryPort
    ) {
        return new ConsultarEstudiantePorIdUseCaseImpl(estudianteRepositoryPort);
    }

    @Bean
    public ConsultarEstudiantePorIdInputPort consultarEstudiantePorIdInputPort(
            final ConsultarEstudiantePorIdUseCase consultarEstudiantePorIdUseCase
    ) {
        return new ConsultarEstudiantePorIdInteractor(consultarEstudiantePorIdUseCase);
    }

    /** HU019: las materias llevan tambien las horas programadas del grupo. */
    @Bean
    ConsultarMateriasEstudianteUseCase consultarMateriasEstudianteUseCase(final InstitutionalScopePort scopePort, final MateriaEstudianteQueryPort queryPort,
                                                                          final ResumenAsistenciaQueryPort resumenAsistenciaQueryPort,
                                                                          final HorasProgramadasEstudianteQueryPort horasProgramadasQueryPort) {
        return new ConsultarMateriasEstudianteUseCaseImpl(scopePort, queryPort, resumenAsistenciaQueryPort, horasProgramadasQueryPort);
    }

    @Bean
    ConsultarMateriasEstudianteInputPort consultarMateriasEstudianteInputPort(final ConsultarMateriasEstudianteUseCase useCase) {
        return new ConsultarMateriasEstudianteInteractor(useCase);
    }

    /** PAG-SERVIDOR lote 1: "Mis materias" del estudiante buscado y paginado en la base, con los mismos indicadores. */
    @Bean
    ConsultarMateriasEstudiantePaginadasUseCase consultarMateriasEstudiantePaginadasUseCase(
            final InstitutionalScopePort scopePort, final MateriaEstudianteQueryPort queryPort,
            final ResumenAsistenciaQueryPort resumenAsistenciaQueryPort, final HorasProgramadasEstudianteQueryPort horasProgramadasQueryPort) {
        return new ConsultarMateriasEstudiantePaginadasUseCaseImpl(scopePort, queryPort, resumenAsistenciaQueryPort, horasProgramadasQueryPort);
    }

    @Bean
    ConsultarMateriasEstudiantePaginadasInputPort consultarMateriasEstudiantePaginadasInputPort(
            final ConsultarMateriasEstudiantePaginadasUseCase useCase) {
        return new ConsultarMateriasEstudiantePaginadasInteractor(useCase);
    }

    /** CIERRE-W2B: indicadores del tablero del estudiante calculados en la base con las mismas materias del listado. */
    @Bean
    ConsultarResumenMateriasEstudianteUseCase consultarResumenMateriasEstudianteUseCase(final InstitutionalScopePort scopePort,
                                                                                         final ResumenMateriasEstudianteQueryPort queryPort) {
        return new ConsultarResumenMateriasEstudianteUseCaseImpl(scopePort, queryPort);
    }

    @Bean
    ConsultarResumenMateriasEstudianteInputPort consultarResumenMateriasEstudianteInputPort(final ConsultarResumenMateriasEstudianteUseCase useCase) {
        return new ConsultarResumenMateriasEstudianteInteractor(useCase);
    }

    @Bean
    ConsultarHorariosEstudianteUseCase consultarHorariosEstudianteUseCase(final InstitutionalScopePort scopePort, final HorarioEstudianteQueryPort queryPort) {
        return new ConsultarHorariosEstudianteUseCaseImpl(scopePort, queryPort);
    }

    @Bean
    ConsultarHorariosEstudianteInputPort consultarHorariosEstudianteInputPort(final ConsultarHorariosEstudianteUseCase useCase) {
        return new ConsultarHorariosEstudianteInteractor(useCase);
    }

    @Bean
    ConsultarSesionesMateriaEstudianteUseCase consultarSesionesMateriaEstudianteUseCase(final InstitutionalScopePort scopePort, final SesionMateriaEstudianteQueryPort queryPort, final AsistenciaSesionEstudianteQueryPort asistenciaPort, final SesionProcedenciaQueryPort procedenciaPort, final ParameterCatalogPort parameterCatalogPort) {
        return new ConsultarSesionesMateriaEstudianteUseCaseImpl(scopePort, queryPort, asistenciaPort, procedenciaPort, parameterCatalogPort);
    }

    @Bean
    ConsultarSesionesMateriaEstudianteInputPort consultarSesionesMateriaEstudianteInputPort(final ConsultarSesionesMateriaEstudianteUseCase useCase) {
        return new ConsultarSesionesMateriaEstudianteInteractor(useCase);
    }

    @Bean
    ConsultarReclamosEstudianteUseCase consultarReclamosEstudianteUseCase(final InstitutionalScopePort scopePort, final SolicitudRevisionEstudianteQueryPort queryPort) {
        return new ConsultarReclamosEstudianteUseCaseImpl(scopePort, queryPort);
    }

    @Bean
    ConsultarReclamosEstudianteInputPort consultarReclamosEstudianteInputPort(final ConsultarReclamosEstudianteUseCase useCase) {
        return new ConsultarReclamosEstudianteInteractor(useCase);
    }

    /** CULM-001 A.2-7: retiro del reclamo propio pendiente. */
    @Bean
    RetirarReclamoUseCase retirarReclamoUseCase(final InstitutionalScopePort scopePort, final AsistenciaRepositoryPort asistenciaRepositoryPort,
                                                final ObjectProvider<DestinatariosReclamoPort> destinatariosPortProvider,
                                                final RealtimePublisherPort realtimePublisherPort) {
        final DestinatariosReclamoPort destinatariosPort = destinatariosPortProvider.getIfAvailable();
        // H-39: sin el puerto de destinatarios no hay a quien dirigir el evento y el caso de uso conserva el comportamiento anterior.
        return destinatariosPort == null
                ? new RetirarReclamoUseCaseImpl(scopePort, asistenciaRepositoryPort)
                : new RetirarReclamoUseCaseImpl(scopePort, asistenciaRepositoryPort, destinatariosPort, realtimePublisherPort);
    }

    @Bean
    RetirarReclamoInputPort retirarReclamoInputPort(final RetirarReclamoUseCase useCase) {
        return new RetirarReclamoInteractor(useCase);
    }

    /** HU018: estructura curricular por semestres de los planes activos del estudiante. */
    @Bean
    ConsultarPlanEstudioEstudianteUseCase consultarPlanEstudioEstudianteUseCase(final InstitutionalScopePort scopePort,
                                                                                final PlanEstudioEstudianteQueryPort port) {
        return new ConsultarPlanEstudioEstudianteUseCaseImpl(scopePort, port);
    }

    @Bean
    ConsultarPlanEstudioEstudianteInputPort consultarPlanEstudioEstudianteInputPort(final ConsultarPlanEstudioEstudianteUseCase useCase) {
        return new ConsultarPlanEstudioEstudianteInteractor(useCase);
    }
}
