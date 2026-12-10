package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository;

import org.springframework.beans.factory.ObjectProvider;
import co.edu.uco.asistenciasuco.application.secondaryports.catalog.ParameterCatalogPort;
import co.edu.uco.asistenciasuco.application.exception.catalog.MensajeUsuarioErrorCode;
import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.AsistenciaProgramaQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.projection.FranjaHorarioRepositoryProjection;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.entity.SpAsistenciaSesionPaginadoEntity;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.entity.SpGrupoProgramaPaginadoEntity;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.entity.SpSesionGrupoPaginadoEntity;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.query.JpaQueryExecutor;
import co.edu.uco.asistenciasuco.infrastructure.observability.correlation.CorrelationIdContext;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import jakarta.persistence.Query;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.function.UnaryOperator;
import org.springframework.stereotype.Repository;

/**
 * HU064/HU060/HU061: native EXEC de los SP paginados de lectura. El SP filtra por el usuario ejecutor (vistas
 * {@code uv_auth_*}), por lo que el aislamiento por programa queda en el provider DB.
 */
@Repository
public class AsistenciaProgramaJpaRepository implements AsistenciaProgramaQueryPort {

    static final String SQL_GRUPOS = """
            EXEC dbo.usp_consultar_grupos_paginado
                 @idUsuarioEjecutor = :idUsuarioEjecutor,
                 @idCorrelacion = :idCorrelacion,
                 @idPeriodoAcademico = :idPeriodoAcademico,
                 @idAsignatura = NULL,
                 @filtroTexto = :filtroTexto,
                 @numeroPagina = :numeroPagina,
                 @tamanoPagina = :tamanoPagina,
                 @codigoCaracter = :codigoCaracter
            """;
    static final String SQL_SESIONES = """
            EXEC dbo.usp_consultar_sesiones_grupo_paginado
                 @idUsuarioEjecutor = :idUsuarioEjecutor,
                 @idCorrelacion = :idCorrelacion,
                 @idGrupo = :idGrupo,
                 @fechaDesde = :fechaDesde,
                 @fechaHasta = :fechaHasta,
                 @numeroSemana = NULL,
                 @numeroPagina = :numeroPagina,
                 @tamanoPagina = :tamanoPagina
            """;
    static final String SQL_ASISTENCIAS = """
            EXEC dbo.usp_consultar_asistencias_sesion_paginado
                 @idUsuarioEjecutor = :idUsuarioEjecutor,
                 @idCorrelacion = :idCorrelacion,
                 @idSesion = :idSesion,
                 @idRazonCausa = NULL,
                 @asistio = :asistio,
                 @numeroPagina = :numeroPagina,
                 @tamanoPagina = :tamanoPagina
            """;
    private final EntityManager entityManager;
    private final ObjectProvider<ParameterCatalogPort> parametros;

    public AsistenciaProgramaJpaRepository(final EntityManager entityManager, final ObjectProvider<ParameterCatalogPort> parametros) {
        this.entityManager = Objects.requireNonNull(entityManager, "EntityManager es obligatorio.");
        this.parametros = Objects.requireNonNull(parametros, "Proveedor de ParameterCatalogPort es obligatorio.");
    }

    @Override
    public Pagina<GrupoProgramaProjection> consultarGrupos(final UUID idUsuarioEjecutor, final UUID idPeriodoAcademico,
                                                            final String busqueda, final String codigoCaracter,
                                                            final int pagina, final int tamano) {
        return conFranjas(consultar("consultarGruposPrograma", "No fue posible consultar los grupos del programa.",
                SQL_GRUPOS, SpGrupoProgramaPaginadoEntity.class, idUsuarioEjecutor, pagina, tamano,
                q -> q.setParameter("idPeriodoAcademico", idPeriodoAcademico).setParameter("filtroTexto", busqueda)
                        .setParameter("codigoCaracter", codigoCaracter),
                SpGrupoProgramaPaginadoEntity::totalRegistros,
                e -> new GrupoProgramaProjection(e.id(), e.codigo(), e.nombre(), e.idAsignatura(), e.nombreAsignatura(),
                        e.idDocente(), e.capacidadMaximaPermitida(), e.estudiantesActivos(), e.cuposDisponibles(),
                        Boolean.TRUE.equals(e.grupoEstaHablitado()), e.fechaInicioPeriodoAcademico(),
                        e.fechaFinPeriodoAcademico(), List.of(), e.idProgramaResponsable(),
                        e.nombreProgramaResponsable(), Boolean.TRUE.equals(e.esResponsable()), e.nombreDocente(),
                        e.idPeriodoAcademico(), e.nombrePeriodoAcademico())));
    }

    /** CIERRE-W2A: agrega a cada grupo de la pagina su horario semanal (una sola consulta para toda la pagina). */
    private Pagina<GrupoProgramaProjection> conFranjas(final Pagina<GrupoProgramaProjection> grupos) {
        if (grupos.elementos().isEmpty()) {
            return grupos;
        }
        final Map<UUID, List<FranjaHorarioRepositoryProjection>> porGrupo = JpaQueryExecutor.execute(
                "consultarHorarioGruposPrograma", "No fue posible consultar el horario de los grupos del programa.",
                () -> GrupoHorariosJpaSupport.franjasPorGrupo(entityManager,
                        grupos.elementos().stream().map(GrupoProgramaProjection::id).toList()));
        return new Pagina<>(grupos.elementos().stream()
                .map(g -> new GrupoProgramaProjection(g.id(), g.codigo(), g.nombre(), g.idAsignatura(), g.nombreAsignatura(),
                        g.idDocente(), g.capacidadMaxima(), g.estudiantesActivos(), g.cuposDisponibles(), g.habilitado(),
                        g.inicioPeriodo(), g.finPeriodo(), porGrupo.getOrDefault(g.id(), List.of()),
                        g.idProgramaResponsable(), g.nombreProgramaResponsable(), g.esResponsable(), g.nombreDocente(),
                        g.idPeriodoAcademico(), g.nombrePeriodoAcademico()))
                .toList(), grupos.total());
    }

    @Override
    public Pagina<SesionGrupoProjection> consultarSesionesGrupo(final UUID idUsuarioEjecutor, final UUID idGrupo,
                                                                 final LocalDate desde, final LocalDate hasta,
                                                                 final int pagina, final int tamano) {
        final ZoneId zona = zonaInstitucional();
        return consultar("consultarSesionesGrupo", "No fue posible consultar las sesiones del grupo.",
                SQL_SESIONES, SpSesionGrupoPaginadoEntity.class, idUsuarioEjecutor, pagina, tamano,
                q -> q.setParameter("idGrupo", idGrupo).setParameter("fechaDesde", inicioDiaUtc(desde, zona))
                        .setParameter("fechaHasta", finDiaUtc(hasta, zona)),
                SpSesionGrupoPaginadoEntity::totalRegistros,
                e -> new SesionGrupoProjection(e.id(), e.idGrupo(), e.codigoGrupo(), e.nombreGrupo(), e.nombre(),
                        e.numero(), e.codigo(), e.numeroSemana(), e.fechaHoraInicio(), e.fechaHoraFin()));
    }

    /**
     * E2E P2 F-03: las sesiones se guardan en UTC; el dia del filtro es el de la zona institucional que ya usa el resto del
     * sistema (parametro TIEMPO/ZONA_HORARIA_IANA, el equivalente IANA de TIEMPO/ZONA_HORARIA_SQLSERVER), sin literal en el codigo.
     */
    private ZoneId zonaInstitucional() {
        return ZoneId.of(parametros.getObject().getRequiredParameter("TIEMPO", "ZONA_HORARIA_IANA").trim());
    }

    /** Primer instante (UTC) del dia {@code dia} en la zona {@code zona}; nulo si no hay filtro. */
    static LocalDateTime inicioDiaUtc(final LocalDate dia, final ZoneId zona) {
        return dia == null ? null : dia.atStartOfDay(zona).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
    }

    /** Ultimo instante (UTC, precision de DATETIME2) del dia {@code dia} en la zona {@code zona}: el limite {@code hasta} es inclusivo. */
    static LocalDateTime finDiaUtc(final LocalDate dia, final ZoneId zona) {
        return dia == null ? null : dia.plusDays(1).atStartOfDay(zona).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime().minusNanos(100);
    }

    @Override
    public Pagina<AsistenciaSesionProjection> consultarAsistenciasSesion(final UUID idUsuarioEjecutor,
                                                                          final UUID idSesion, final Boolean asistio,
                                                                          final int pagina, final int tamano) {
        return consultar("consultarAsistenciasSesion", "No fue posible consultar las asistencias de la sesion.",
                SQL_ASISTENCIAS, SpAsistenciaSesionPaginadoEntity.class, idUsuarioEjecutor, pagina, tamano,
                q -> q.setParameter("idSesion", idSesion).setParameter("asistio", asistio),
                SpAsistenciaSesionPaginadoEntity::totalRegistros,
                e -> new AsistenciaSesionProjection(e.idDetalleAsistencia(), e.idSesion(), e.nombreSesion(),
                        e.idEstudiante(),
                        e.numeroIdentificacion() == null ? null : String.valueOf(e.numeroIdentificacion()),
                        e.nombreCompleto(), Boolean.TRUE.equals(e.asistio()), e.codigoRazonCausa(),
                        e.nombreRazonCausa(), e.fechaHoraInicio(), e.fechaHoraFin()));
    }

    private <E, P> Pagina<P> consultar(final String operacion, final String mensajeFallo, final String sql,
                                       final Class<E> tipo, final UUID idUsuarioEjecutor, final int pagina,
                                       final int tamano, final UnaryOperator<Query> filtros,
                                       final Function<E, Integer> total, final Function<E, P> mapper) {
        final UUID correlationId = CorrelationIdContext.require();
        return JpaQueryExecutor.execute(operacion, mensajeFallo, () -> {
            final List<?> filas;
            try {
                filas = filtros.apply(entityManager.createNativeQuery(sql, tipo)
                                .setParameter("idUsuarioEjecutor", idUsuarioEjecutor)
                                .setParameter("idCorrelacion", correlationId)
                                .setParameter("numeroPagina", pagina)
                                .setParameter("tamanoPagina", tamano))
                        .getResultList();
            } catch (final PersistenceException exception) {
                if (esPaginacionInvalida(exception)) {
                    throw new ValidationException(MensajeUsuarioErrorCode.PAG_001);
                }
                throw exception;
            }
            final List<E> entidades = filas.stream().map(tipo::cast).toList();
            final ToIntFunction<E> totalDe = e -> total.apply(e) == null ? 0 : total.apply(e);
            final int totalRegistros = entidades.isEmpty() ? 0 : totalDe.applyAsInt(entidades.getFirst());
            return new Pagina<>(entidades.stream().map(mapper).toList(), totalRegistros);
        });
    }

    /** El SP rechaza la paginacion fuera de rango con DBCODE=PAG_001: es una entrada invalida (400). */
    private static boolean esPaginacionInvalida(final Throwable exception) {
        for (Throwable actual = exception; actual != null; actual = actual.getCause()) {
            if (actual.getMessage() != null && actual.getMessage().contains("DBCODE=PAG_001|")) {
                return true;
            }
        }
        return false;
    }
}
