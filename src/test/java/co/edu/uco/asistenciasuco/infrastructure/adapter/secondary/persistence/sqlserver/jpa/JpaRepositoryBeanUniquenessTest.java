package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;

import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.procedure.JpaProcedureExecutor;
import jakarta.persistence.EntityManager;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.annotation.PersistenceExceptionTranslationPostProcessor;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Verifica, por component scanning real, que cada Port de persistencia tenga una unica implementacion JPA
 * activa (BM-06A-05). Escanea solo el paquete de repositories con EntityManager y TransactionOperations
 * simulados: no requiere SQL Server y no ejecuta SQL.
 */
class JpaRepositoryBeanUniquenessTest {

    private static final String REPOSITORY_PACKAGE =
            "co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository";
    private static final String PORT_PACKAGE = "co.edu.uco.asistenciasuco.application.secondaryports.";
    // 31 repositories de Port (MAINT-003F: + SesionProcedenciaJpaRepository; LB-004D: + SoporteArchivoJpaRepository,
    // SolicitudRevisionDocenteJpaRepository y AsistenciaSesionEstudianteJpaRepository) + AuditEventJpaRepository
    // (@Repository sin Port, TD-010 OPTION A). HU076-HU078: + ProgramaAcademicoJpaRepository y CatalogoProgramaJpaRepository; HU062-HU093: + DocenteProgramaJpaRepository y TipoVinculacionJpaRepository; +1 por la integracion de HU121-HU122/HU154 (ramas que no actualizaron el conteo); HU065-HU070: + CoordinadorIndicadoresJpaRepository; HU102-HU144: + DecanoIndicadoresJpaRepository; HU133-HU139: + AdminIndicadoresJpaRepository; develop (HU096-HU098, HU064-HU060, HU104-HU145): + PeriodoAcademicoCommandJpaRepository, AsistenciaProgramaJpaRepository, FacultadDecanoJpaRepository; SEC-BASELINE-017: + ExternalIdentityLinkJpaRepository; HU010-HU011: + SolicitudRevisionEstudianteJpaRepository; HU051: + RetiroEstudianteGrupoJpaRepository; HU053-HU055: + SolicitudIngresoGrupoJpaRepository; HU008: + OfertaGruposEstudianteJpaRepository; HU094-HU095: + DocenteProgramaReporteJpaRepository; HU006: + PerfilUsuarioJpaRepository; HU112-HU157: + ConsultasTransversalesJpaRepository (HU153 agrego y luego retiro TipoIdentificacionCommandJpaRepository: catalogo de solo consulta); HU159: + CorreccionIdentidadJpaRepository; HU176B: + MatriculaQrJpaRepository; CULM-001 B.1: + SesionCancelacionJpaRepository y DiaFestivoJpaRepository.  CULM-001 DEC-064: + SesionManualJpaRepository.
    // IDENT-001: + VerificacionCorreoJpaRepository (verificacion de correo, reenvio y token de un solo uso).
    // F3: + OfertaCreacionGruposDocenteJpaRepository (oferta de asignaturas del docente para crear grupos).
    // CULM-001 A: - SolicitudIngresoGrupoJpaRepository (HU053-HU055 descartadas).
    // Integracion CULM-001 (A + B.1): 56 - 1 (A) + 2 (B.1: SesionCancelacion y DiaFestivo) = 57.
    // CULM-001 B.2: + TomaAsistenciaJpaRepository, AsistenciaQrJpaRepository y ResumenAsistenciaJpaRepository = 60.
    // CULM-001 D.4: + AdmisionEstudianteJpaRepository y ProgramaInstitucionJpaRepository = 62.
    // CULM-001 D.2: + ConfiguracionReclamosJpaRepository (configuracion del formulario de reclamos) = 63.
    // CULM-001 B2NM: + AsignaturaPlanEstudioJpaRepository = 64.
    // CULM-001 D.5: + CargaUsuariosJpaRepository (validacion de carga masiva) = 65.
    // CULM-001 C.1: + AlertaInasistenciaJpaRepository, RevisionCancelacionJpaRepository y RealtimeAudienciaJpaRepository = 68.
    // DEC-065 (4): - OfertaCreacionGruposDocenteJpaRepository (el docente ya no crea grupos) = 68.
    // HU018 / HU019: + PlanEstudioEstudianteJpaRepository y HorasProgramadasEstudianteJpaRepository = 70.
    // DEC-074: - CargaUsuariosJpaRepository (se retira la carga masiva) = 69.
    // INT-003: + MensajeCatalogoJpaRepository (sincronizacion de mensajes desde MessageUcoLab) = 70.
    // CIERRE-W1B: - DocenteJpaRepository (se retira el directorio general /api/v1/docentes) = 69.
    // CIERRE-W3I: + un repositorio de indicadores del docente (resumen de grupos) = 70.
    // CIERRE-W2B: + ResumenMateriasEstudianteJpaRepository (resumen del tablero del estudiante) = 71.
    // ATA D1: + AvisoFaltaSesionJpaRepository (marca de aviso de falta por sesion) = 72.
    // ATA D7: + SesionCalendarioJpaRepository (calendario de sesiones del estudiante y del docente) = 73.
    // ATA D10: + FaltaReclamableJpaRepository (faltas por reclamar del estudiante) = 74.
    // ATA D11: - OfertaGruposEstudianteJpaRepository (se retira la oferta de grupos del estudiante, HU008) = 73.
    // MEJORAS-SERGIO-2026-11-18: - TipoVinculacionJpaRepository (se retira el tipo de vinculacion del docente) = 72.
    // NOTOMA-001: + AvisoSesionSinTomaJpaRepository (aviso a la coordinacion de la sesion sin toma) = 73.
    // Migracion 63 de BD: + EstudianteSemestreJpaRepository (semestre actual del estudiante en el programa) = 74.
    // SES-GEN-01: + HorarioGrupoPrevisualizacionJpaRepository (previsualizacion del horario del grupo) = 75.
    // Catalogos del sistema (solo lectura): + CatalogosSistemaJpaRepository = 76.
    // DEC-081: + RecesoAcademicoJpaRepository (receso academico del periodo) = 77.
    // INT-004: + ParametroCatalogoJpaRepository (usp_sincronizar_parametro_catalogo_externo) = 78.
    // UTC-ZONA-001: + SesionHorarioLocalJpaRepository (job de hora local y zona de sesiones futuras) = 79.
    private static final int EXPECTED_REPOSITORIES = 79;

    @Test
    void cada_port_tiene_exactamente_un_repository_activo_con_provider_sqlserver() {
        new ApplicationContextRunner()
                .withUserConfiguration(RepositoryScanConfiguration.class)
                .withPropertyValues(
                        "app.adapters.message-catalog.provider=sqlserver",
                        "app.adapters.parameter-catalog.provider=sqlserver")
                .run(context -> {
                    assertNull(context.getStartupFailure(), "El contexto de repositories debe arrancar");
                    final Map<String, Integer> portCounts = countImplementationsPerPort(context);

                    assertEquals(EXPECTED_REPOSITORIES, countRepositoryBeans(context), "Repositories productivos activos");
                    portCounts.forEach((port, count) ->
                            assertEquals(1, count, "El port " + port + " debe tener exactamente una implementacion"));
                });
    }

    @Test
    void con_provider_de_catalogo_alternativo_no_queda_repository_jpa_compitiendo() {
        new ApplicationContextRunner()
                .withUserConfiguration(RepositoryScanConfiguration.class)
                .withPropertyValues(
                        "app.adapters.message-catalog.provider=AZURE",
                        "app.adapters.parameter-catalog.provider=AZURE_APPCONFIG")
                .run(context -> {
                    assertNull(context.getStartupFailure(), "El contexto de repositories debe arrancar");
                    final Map<String, Integer> portCounts = countImplementationsPerPort(context);

                    assertEquals(0, portCounts.getOrDefault("MessageCatalogPort", 0));
                    assertEquals(0, portCounts.getOrDefault("ParameterCatalogPort", 0));
                });
    }

    /**
     * {@code @Repository} activa la traduccion de excepciones de persistencia, que envuelve el bean en un
     * proxy. Spring Boot usa CGLIB por defecto ({@code proxy-target-class=true}), que no puede subclasear
     * una clase {@code final}: el arranque debe completar con repositories no finales.
     */
    @Test
    void repositories_jpa_son_proxiables_con_traduccion_de_excepciones_de_persistencia_y_cglib() {
        final PersistenceExceptionTranslationPostProcessor translation = new PersistenceExceptionTranslationPostProcessor();
        translation.setProxyTargetClass(true);

        new ApplicationContextRunner()
                .withUserConfiguration(RepositoryScanConfiguration.class)
                .withBean("persistenceExceptionTranslationPostProcessor",
                        PersistenceExceptionTranslationPostProcessor.class, () -> translation)
                .withPropertyValues(
                        "app.adapters.message-catalog.provider=sqlserver",
                        "app.adapters.parameter-catalog.provider=sqlserver")
                .run(context -> assertNull(context.getStartupFailure(),
                        "Los @Repository deben poder proxearse con CGLIB (sin clases final)"));
    }

    private static Map<String, Integer> countImplementationsPerPort(final ApplicationContext context) {
        final Map<String, Integer> counts = new HashMap<>();
        for (final String beanName : context.getBeanDefinitionNames()) {
            final Class<?> type = context.getType(beanName);
            if (type == null || !REPOSITORY_PACKAGE.equals(type.getPackageName())) {
                continue;
            }
            for (final Class<?> implemented : type.getInterfaces()) {
                if (implemented.getName().startsWith(PORT_PACKAGE)) {
                    counts.merge(implemented.getSimpleName(), 1, Integer::sum);
                }
            }
        }
        return counts;
    }

    private static int countRepositoryBeans(final ApplicationContext context) {
        int total = 0;
        for (final String beanName : context.getBeanDefinitionNames()) {
            final Class<?> type = context.getType(beanName);
            if (type != null && REPOSITORY_PACKAGE.equals(type.getPackageName())) {
                total++;
            }
        }
        return total;
    }

    @Configuration(proxyBeanMethods = false)
    @ComponentScan(basePackages = REPOSITORY_PACKAGE)
    static class RepositoryScanConfiguration {

        @Bean
        EntityManager entityManager() {
            return mock(EntityManager.class);
        }

        @Bean
        JpaProcedureExecutor jpaProcedureExecutor(final EntityManager entityManager) {
            return new JpaProcedureExecutor(entityManager);
        }

        @Bean
        TransactionOperations transactionOperations() {
            return mock(TransactionOperations.class);
        }
    }
}
