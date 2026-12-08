package co.edu.uco.asistenciasuco.infrastructure.config.wiring;

import co.edu.uco.asistenciasuco.application.features.alertainasistencia.common.EvaluadorAlertasInasistencia;
import co.edu.uco.asistenciasuco.application.features.asistencia.consultarresumenasistencia.primaryports.ConsultarResumenAsistenciaGrupoInputPort;
import co.edu.uco.asistenciasuco.application.features.asistencia.consultarresumenasistencia.usecase.impl.ConsultarResumenAsistenciaGrupoUseCaseImpl;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.abrirtoma.primaryports.AbrirTomaAsistenciaInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.abrirtoma.usecase.impl.AbrirTomaAsistenciaUseCaseImpl;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.cerrartoma.primaryports.CerrarTomaAsistenciaInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.cerrartoma.usecase.impl.CerrarTomaAsistenciaUseCaseImpl;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.cerrartomasvencidas.primaryports.CerrarTomasVencidasInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.cerrartomasvencidas.usecase.impl.CerrarTomasVencidasUseCaseImpl;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.SesionTitularAcceso;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.TomaAsistenciaAcceso;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.TomaAsistenciaEventos;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarasistenciastoma.primaryports.ConsultarAsistenciasTomaInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarasistenciastoma.usecase.impl.ConsultarAsistenciasTomaUseCaseImpl;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarasistenciastomafiltradas.primaryports.ConsultarAsistenciasTomaFiltradasInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarasistenciastomafiltradas.usecase.impl.ConsultarAsistenciasTomaFiltradasUseCaseImpl;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarfaltantestoma.primaryports.ConsultarFaltantesTomaInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarfaltantestoma.usecase.impl.ConsultarFaltantesTomaUseCaseImpl;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarregistrossesion.primaryports.ConsultarRegistrosSesionInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarregistrossesion.usecase.impl.ConsultarRegistrosSesionUseCaseImpl;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarresumensesion.primaryports.ConsultarResumenTomasSesionInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarresumensesion.usecase.impl.ConsultarResumenTomasSesionUseCaseImpl;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarresumensesionpaginado.primaryports.ConsultarResumenTomasSesionPaginadoInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarresumensesionpaginado.usecase.impl.ConsultarResumenTomasSesionPaginadoUseCaseImpl;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultartomassesion.primaryports.ConsultarTomasSesionInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultartomassesion.usecase.impl.ConsultarTomasSesionUseCaseImpl;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.marcarasistenciastomamasivo.primaryports.MarcarAsistenciasTomaMasivoInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.marcarasistenciastomamasivo.usecase.impl.MarcarAsistenciasTomaMasivoUseCaseImpl;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.registrarasistenciastoma.primaryports.RegistrarAsistenciasTomaInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.registrarasistenciastoma.usecase.impl.RegistrarAsistenciasTomaUseCaseImpl;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimePublisherPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.ResumenAsistenciaQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.SesionProcedenciaQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.TomaAsistenciaRepositoryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.security.InstitutionalScopePort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Composition Root de las tomas de asistencia y del resumen por horas (CULM-001 B.2, DEC-013). */
@Configuration(proxyBeanMethods = false)
public class TomaAsistenciaWiringConfiguration {

    @Bean
    public TomaAsistenciaAcceso tomaAsistenciaAcceso(final TomaAsistenciaRepositoryPort repositorio, final InstitutionalScopePort scope) {
        return new TomaAsistenciaAcceso(repositorio, scope);
    }

    @Bean
    public SesionTitularAcceso sesionTitularAcceso(final SesionProcedenciaQueryPort sesiones, final InstitutionalScopePort scope) {
        return new SesionTitularAcceso(sesiones, scope);
    }

    @Bean
    public TomaAsistenciaEventos tomaAsistenciaEventos(final RealtimePublisherPort realtimePublisherPort) {
        return new TomaAsistenciaEventos(realtimePublisherPort);
    }

    @Bean
    public AbrirTomaAsistenciaInputPort abrirTomaAsistenciaInputPort(final SesionTitularAcceso sesiones,
                                                                     final TomaAsistenciaRepositoryPort repositorio,
                                                                     final TomaAsistenciaAcceso acceso,
                                                                     final TomaAsistenciaEventos eventos) {
        return new AbrirTomaAsistenciaUseCaseImpl(sesiones, repositorio, acceso, eventos);
    }

    @Bean
    public ConsultarTomasSesionInputPort consultarTomasSesionInputPort(final SesionTitularAcceso sesiones,
                                                                       final TomaAsistenciaRepositoryPort repositorio) {
        return new ConsultarTomasSesionUseCaseImpl(sesiones, repositorio);
    }

    @Bean
    public ConsultarResumenTomasSesionInputPort consultarResumenTomasSesionInputPort(final SesionTitularAcceso sesiones,
                                                                                     final TomaAsistenciaRepositoryPort repositorio) {
        return new ConsultarResumenTomasSesionUseCaseImpl(sesiones, repositorio);
    }

    @Bean
    public CerrarTomaAsistenciaInputPort cerrarTomaAsistenciaInputPort(final TomaAsistenciaAcceso acceso,
                                                                       final TomaAsistenciaRepositoryPort repositorio,
                                                                       final TomaAsistenciaEventos eventos,
                                                                       final EvaluadorAlertasInasistencia evaluador) {
        return new CerrarTomaAsistenciaUseCaseImpl(acceso, repositorio, eventos, evaluador);
    }

    @Bean
    public RegistrarAsistenciasTomaInputPort registrarAsistenciasTomaInputPort(final TomaAsistenciaAcceso acceso,
                                                                               final TomaAsistenciaRepositoryPort repositorio,
                                                                               final TomaAsistenciaEventos eventos,
                                                                               final EvaluadorAlertasInasistencia evaluador) {
        return new RegistrarAsistenciasTomaUseCaseImpl(acceso, repositorio, eventos, evaluador);
    }

    @Bean
    public ConsultarAsistenciasTomaInputPort consultarAsistenciasTomaInputPort(final TomaAsistenciaAcceso acceso,
                                                                               final TomaAsistenciaRepositoryPort repositorio) {
        return new ConsultarAsistenciasTomaUseCaseImpl(acceso, repositorio);
    }

    @Bean
    public ConsultarFaltantesTomaInputPort consultarFaltantesTomaInputPort(final TomaAsistenciaAcceso acceso,
                                                                           final TomaAsistenciaRepositoryPort repositorio) {
        return new ConsultarFaltantesTomaUseCaseImpl(acceso, repositorio);
    }

    @Bean
    public CerrarTomasVencidasInputPort cerrarTomasVencidasInputPort(final TomaAsistenciaRepositoryPort repositorio,
                                                                     final TomaAsistenciaEventos eventos,
                                                                     final EvaluadorAlertasInasistencia evaluador) {
        return new CerrarTomasVencidasUseCaseImpl(repositorio, eventos, evaluador);
    }

    @Bean
    public ConsultarResumenAsistenciaGrupoInputPort consultarResumenAsistenciaGrupoInputPort(final InstitutionalScopePort scope,
                                                                                             final ResumenAsistenciaQueryPort resumen) {
        return new ConsultarResumenAsistenciaGrupoUseCaseImpl(scope, resumen);
    }

    // PAG-SERVIDOR lote 6: toma filtrada, acciones masivas, resumen y detalle de la sesion paginados en la BD.
    @Bean
    public ConsultarAsistenciasTomaFiltradasInputPort consultarAsistenciasTomaFiltradasInputPort(final TomaAsistenciaAcceso acceso,
                                                                                                 final TomaAsistenciaRepositoryPort repositorio) {
        return new ConsultarAsistenciasTomaFiltradasUseCaseImpl(acceso, repositorio);
    }

    @Bean
    public MarcarAsistenciasTomaMasivoInputPort marcarAsistenciasTomaMasivoInputPort(final TomaAsistenciaAcceso acceso,
                                                                                     final TomaAsistenciaRepositoryPort repositorio,
                                                                                     final TomaAsistenciaEventos eventos,
                                                                                     final EvaluadorAlertasInasistencia evaluador) {
        return new MarcarAsistenciasTomaMasivoUseCaseImpl(acceso, repositorio, eventos, evaluador);
    }

    @Bean
    public ConsultarResumenTomasSesionPaginadoInputPort consultarResumenTomasSesionPaginadoInputPort(final SesionTitularAcceso sesiones,
                                                                                                     final TomaAsistenciaRepositoryPort repositorio) {
        return new ConsultarResumenTomasSesionPaginadoUseCaseImpl(sesiones, repositorio);
    }

    @Bean
    public ConsultarRegistrosSesionInputPort consultarRegistrosSesionInputPort(final SesionTitularAcceso sesiones,
                                                                               final TomaAsistenciaRepositoryPort repositorio) {
        return new ConsultarRegistrosSesionUseCaseImpl(sesiones, repositorio);
    }
}
