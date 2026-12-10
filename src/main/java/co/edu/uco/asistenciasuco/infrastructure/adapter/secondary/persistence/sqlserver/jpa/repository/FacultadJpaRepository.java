package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository;

import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.PaginaProjection;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.query.NativeRowValues;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.FacultadCommandPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.FacultadQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.FacultadProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.IndicadoresFacultadesProjection;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.mapper.AcademicViewJpaProjectionMapper;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.entity.UvFacultadEntity;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.procedure.JpaProcedureExecutor;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.query.JpaQueryExecutor;
import co.edu.uco.asistenciasuco.infrastructure.observability.correlation.CorrelationIdContext;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Consulta JPA-only de {@code uv_facultad} y comando sobre {@code usp_crear_facultad} (LB-008 JPA-05 / HU116). */
@Repository
public class FacultadJpaRepository implements FacultadQueryPort, FacultadCommandPort {
    private static final String PARAM_ID_CORRELACION = "idCorrelacion";
    private static final String PARAM_ID_USUARIO_EJECUTOR = "idUsuarioEjecutor";

    static final String SQL_CREAR_FACULTAD = """
            EXEC dbo.usp_crear_facultad
                 @id = :id,
                 @nombre = :nombre,
                 @idInstitucion = :idInstitucion,
                 @idDecano = :idDecano,
                 @idCorrelacion = :idCorrelacion,
                 @idUsuarioEjecutor = :idUsuarioEjecutor
            """;
    static final String OP_CREAR_FACULTAD = "crearFacultad";

    static final String SQL_ACTUALIZAR_FACULTAD = """
            EXEC dbo.usp_actualizar_facultad
                 @id = :id,
                 @nombre = :nombre,
                 @idDecano = :idDecano,
                 @idCorrelacion = :idCorrelacion,
                 @idUsuarioEjecutor = :idUsuarioEjecutor
            """;
    static final String OP_ACTUALIZAR_FACULTAD = "actualizarFacultad";

    static final String SQL_CAMBIAR_ESTADO_FACULTAD = """
            EXEC dbo.usp_cambiar_estado_facultad
                 @id = :id,
                 @estaActiva = :estaActiva,
                 @idCorrelacion = :idCorrelacion,
                 @idUsuarioEjecutor = :idUsuarioEjecutor
            """;
    static final String OP_CAMBIAR_ESTADO_FACULTAD = "cambiarEstadoFacultad";

    static final String HQL_SELECT = """
            select f
            from UvFacultadEntity f
            """;
    static final String HQL_LISTAR = HQL_SELECT + "order by f.nombreInstitucion, f.nombreFacultad, f.id";
    static final String HQL_POR_ID = HQL_SELECT + "where f.id = :idFacultad";

    private final EntityManager entityManager;
    private final JpaProcedureExecutor procedureExecutor;

    public FacultadJpaRepository(final EntityManager entityManager) {
        this(entityManager, null);
    }

    @Autowired
    public FacultadJpaRepository(final EntityManager entityManager, final JpaProcedureExecutor procedureExecutor) {
        this.entityManager = Objects.requireNonNull(entityManager, "El EntityManager de facultades es obligatorio.");
        this.procedureExecutor = procedureExecutor;
    }

    // COMMANDS

    @Override
    public void crearFacultad(final CrearFacultadCommand command) {
        final UUID correlationId = CorrelationIdContext.require();

        final Map<String, Object> parametros = new LinkedHashMap<>();
        parametros.put("id", command.id());
        parametros.put("nombre", command.nombre());
        parametros.put("idInstitucion", command.idInstitucion());
        parametros.put("idDecano", command.idDecano());
        parametros.put(PARAM_ID_CORRELACION, correlationId);
        parametros.put(PARAM_ID_USUARIO_EJECUTOR, command.actorUsuarioId());

        procedureExecutor.execute(OP_CREAR_FACULTAD, SQL_CREAR_FACULTAD, parametros, correlationId);
    }

    @Override
    public void actualizarFacultad(final ActualizarFacultadCommand command) {
        final UUID correlationId = CorrelationIdContext.require();

        final Map<String, Object> parametros = new LinkedHashMap<>();
        parametros.put("id", command.id());
        parametros.put("nombre", command.nombre());
        parametros.put("idDecano", command.idDecano());
        parametros.put(PARAM_ID_CORRELACION, correlationId);
        parametros.put(PARAM_ID_USUARIO_EJECUTOR, command.actorUsuarioId());

        procedureExecutor.execute(OP_ACTUALIZAR_FACULTAD, SQL_ACTUALIZAR_FACULTAD, parametros, correlationId);
    }

    @Override
    public void cambiarEstadoFacultad(final CambiarEstadoFacultadCommand command) {
        final UUID correlationId = CorrelationIdContext.require();

        final Map<String, Object> parametros = new LinkedHashMap<>();
        parametros.put("id", command.id());
        parametros.put("estaActiva", command.activa());
        parametros.put(PARAM_ID_CORRELACION, correlationId);
        parametros.put(PARAM_ID_USUARIO_EJECUTOR, command.actorUsuarioId());

        procedureExecutor.execute(OP_CAMBIAR_ESTADO_FACULTAD, SQL_CAMBIAR_ESTADO_FACULTAD, parametros, correlationId);
    }

    // QUERIES

    @Override
    public List<FacultadProjection> consultarFacultades() {
        return JpaQueryExecutor.execute(
                "consultarFacultades",
                "No fue posible consultar las facultades desde base de datos.",
                () -> entityManager.createQuery(HQL_LISTAR, UvFacultadEntity.class).getResultList().stream()
                        .map(AcademicViewJpaProjectionMapper::toFacultad)
                        .toList()
        );
    }

    @Override
    public Optional<FacultadProjection> consultarFacultadPorId(final UUID idFacultad) {
        return JpaQueryExecutor.execute(
                "consultarFacultadPorId",
                "No fue posible consultar la facultad desde base de datos.",
                () -> entityManager.createQuery(HQL_POR_ID, UvFacultadEntity.class)
                        .setParameter("idFacultad", idFacultad)
                        .setMaxResults(1)
                        .getResultList().stream()
                        .findFirst()
                        .map(AcademicViewJpaProjectionMapper::toFacultad)
        );
    }

    /** PAG-SERVIDOR lote 3: facultades filtradas y paginadas en la base (11 columnas, la ultima el total). */
    static final String SQL_FACULTADES_PAGINADAS = """
            EXEC dbo.usp_consultar_facultades_resumen_paginado
                 @idUsuario = :idUsuario,
                 @busqueda = :busqueda,
                 @estaActiva = :estaActiva,
                 @numeroPagina = :numeroPagina,
                 @tamanoPagina = :tamanoPagina,
                 @idCorrelacion = :idCorrelacion
            """;
    static final int COLUMNAS_FACULTADES_PAGINADAS = 11;

    /** E2E P3 F5: indicadores de la cabecera de Facultades en una fila de cuatro columnas (total, activas, inactivas, conDecano). */
    static final String SQL_INDICADORES_FACULTADES = """
            EXEC dbo.usp_consultar_indicadores_facultades
                 @idUsuario = :idUsuario,
                 @idCorrelacion = :idCorrelacion
            """;
    static final int COLUMNAS_INDICADORES_FACULTADES = 4;

    @Override
    public PaginaProjection<FacultadProjection> consultarFacultadesPaginadas(final UUID usuarioEjecutor, final String busqueda,
                                                                             final Boolean estaActiva, final int pagina,
                                                                             final int tamano) {
        final Map<String, Object> parametros = new LinkedHashMap<>();
        parametros.put("idUsuario", usuarioEjecutor);
        parametros.put("busqueda", busqueda);
        parametros.put("estaActiva", estaActiva);
        parametros.put("numeroPagina", pagina);
        parametros.put("tamanoPagina", tamano);
        return PaginaNativaSp.ejecutar(entityManager, "consultarFacultadesPaginadas",
                "No fue posible consultar las facultades desde base de datos.", SQL_FACULTADES_PAGINADAS, parametros,
                COLUMNAS_FACULTADES_PAGINADAS, c -> new FacultadProjection(NativeRowValues.uuid(c[0]), NativeRowValues.texto(c[1]),
                        NativeRowValues.uuid(c[2]), NativeRowValues.texto(c[3]), NativeRowValues.uuid(c[4]), NativeRowValues.texto(c[5]),
                        NativeRowValues.bit(c[6]), NativeRowValues.texto(c[7]), NativeRowValues.entero(c[8]),
                        NativeRowValues.entero(c[9])));
    }

    @Override
    public IndicadoresFacultadesProjection consultarIndicadoresFacultades(final UUID usuarioEjecutor) {
        return JpaQueryExecutor.execute("consultarIndicadoresFacultades", "No fue posible consultar los indicadores de facultades desde base de datos.", () -> {
            final List<?> filas = entityManager.createNativeQuery(SQL_INDICADORES_FACULTADES)
                    .setParameter("idUsuario", usuarioEjecutor)
                    .setParameter(PARAM_ID_CORRELACION, CorrelationIdContext.require())
                    .getResultList();
            if (filas.size() != 1 || ((Object[]) filas.getFirst()).length != COLUMNAS_INDICADORES_FACULTADES) {
                throw new IllegalStateException("usp_consultar_indicadores_facultades debe devolver una fila de " + COLUMNAS_INDICADORES_FACULTADES + " columnas.");
            }
            final Object[] c = (Object[]) filas.getFirst();
            return new IndicadoresFacultadesProjection(NativeRowValues.entero(c[0]), NativeRowValues.entero(c[1]), NativeRowValues.entero(c[2]),
                    NativeRowValues.entero(c[3]));
        }, DbCodeTranslator::traducir);
    }
}
