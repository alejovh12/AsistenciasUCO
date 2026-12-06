package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository;

import co.edu.uco.asistenciasuco.application.exception.ApplicationException;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteArchivoMetadataPort;
import co.edu.uco.asistenciasuco.crosscutting.exception.ErrorKind;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteBorradorDepuracionPort;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteHuerfanoBorradoPort;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.entity.SpSoporteArchivoAutorizadoEntity;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.entity.SpSoporteBorradorVencidoEntity;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.entity.SpSoporteHuerfanoPendienteBorradoEntity;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.error.DatabaseErrorCode;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.error.DatabaseOperationException;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.procedure.JpaProcedureExecutor;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.query.JpaQueryExecutor;
import co.edu.uco.asistenciasuco.infrastructure.observability.correlation.CorrelationIdContext;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;

import java.time.ZoneOffset;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Metadata durable del soporte de revision (LB-004D, ONE_TABLE) sobre SQL Server: registro del borrador
 * ({@code usp_registrar_archivo_soporte}) y lectura autorizada ({@code usp_consultar_archivo_soporte_autorizado}).
 *
 * <p>El propietario es SIEMPRE el usuario autenticado (jamas un dato del cliente). Los instantes
 * {@code DATETIME2(7)} son UTC por contrato de columna y se leen como {@link LocalDateTime} sin zona de la JVM.</p>
 */
@Repository
public class SoporteArchivoJpaRepository implements SoporteArchivoMetadataPort, SoporteBorradorDepuracionPort, SoporteHuerfanoBorradoPort {

    static final String OP_REGISTRAR_SOPORTE = "registrarArchivoSoporte";
    static final String OP_CONSULTAR_SOPORTE = "consultarArchivoSoporteAutorizado";

    static final String OP_CONSULTAR_VENCIDOS = "consultarSoportesBorradorVencidos";
    static final String OP_MARCAR_HUERFANO = "marcarSoporteHuerfano";
    static final String OP_CONSULTAR_PENDIENTES_BORRADO = "consultarSoportesHuerfanosPendientesBorrado";
    static final String OP_MARCAR_OBJETO_BORRADO = "marcarObjetoSoporteBorrado";

    static final String SQL_CONSULTAR_PENDIENTES_BORRADO = """
            EXEC dbo.usp_consultar_soportes_huerfanos_pendientes_borrado
                 @idCorrelacion = :idCorrelacion,
                 @maximoRegistros = :maximoRegistros
            """;

    static final String SQL_MARCAR_OBJETO_BORRADO = """
            EXEC dbo.usp_marcar_objeto_soporte_borrado
                 @idArchivoSoporte = :idArchivoSoporte,
                 @idCorrelacion = :idCorrelacion
            """;

    static final String SQL_CONSULTAR_VENCIDOS = """
            EXEC dbo.usp_consultar_soportes_borrador_vencidos
                 @idCorrelacion = :idCorrelacion,
                 @maximoRegistros = :maximoRegistros
            """;

    static final String SQL_MARCAR_HUERFANO = """
            EXEC dbo.usp_marcar_soporte_huerfano
                 @idArchivoSoporte = :idArchivoSoporte,
                 @idCorrelacion = :idCorrelacion
            """;

    static final String SQL_REGISTRAR_SOPORTE = """
            EXEC dbo.usp_registrar_archivo_soporte
                 @idArchivoSoporte = :idArchivoSoporte,
                 @nombreOriginal = :nombreOriginal,
                 @tipoContenido = :tipoContenido,
                 @tamanioBytes = :tamanioBytes,
                 @checksumSha256 = :checksumSha256,
                 @idCorrelacion = :idCorrelacion,
                 @idUsuarioEjecutor = :idUsuarioEjecutor
            """;

    static final String SQL_CONSULTAR_SOPORTE = """
            EXEC dbo.usp_consultar_archivo_soporte_autorizado
                 @idArchivoSoporte = :idArchivoSoporte,
                 @idCorrelacion = :idCorrelacion,
                 @idUsuarioEjecutor = :idUsuarioEjecutor
            """;

    private final EntityManager entityManager;
    private final JpaProcedureExecutor procedureExecutor;

    public SoporteArchivoJpaRepository(final EntityManager entityManager, final JpaProcedureExecutor procedureExecutor) {
        this.entityManager = Objects.requireNonNull(entityManager, "El EntityManager es obligatorio.");
        this.procedureExecutor = Objects.requireNonNull(procedureExecutor, "El JpaProcedureExecutor es obligatorio.");
    }

    @Override
    public void registrarBorrador(final RegistrarSoporteBorrador comando) {
        Objects.requireNonNull(comando, "El comando para registrar el soporte es obligatorio.");
        final UUID correlationId = CorrelationIdContext.require();

        final Map<String, Object> parametros = new LinkedHashMap<>();
        parametros.put("idArchivoSoporte", comando.fileId());
        parametros.put("nombreOriginal", comando.nombreOriginal());
        parametros.put("tipoContenido", comando.tipoContenido());
        parametros.put("tamanioBytes", comando.tamanioBytes());
        parametros.put("checksumSha256", comando.checksumSha256());
        parametros.put("idCorrelacion", correlationId);
        parametros.put("idUsuarioEjecutor", comando.usuarioPropietario());

        try {
            procedureExecutor.execute(OP_REGISTRAR_SOPORTE, SQL_REGISTRAR_SOPORTE, parametros, correlationId);
        } catch (final ApplicationException rechazo) {
            relanzarSiEsTransitorio(rechazo);
            // La DB respondio con un rechazo de negocio (ARC_00x/SEC_001...): no se escribio nada.
            throw new SoporteMetadataRechazadaException("La DB rechazo el registro del soporte.", rechazo);
        } catch (final DatabaseOperationException tecnico) {
            throw clasificarFalloTecnico(tecnico);
        }
    }

    @Override
    public Optional<SoporteArchivoAutorizado> consultarAutorizado(final UUID fileId, final UUID usuarioEjecutor) {
        Objects.requireNonNull(fileId, "El fileId es obligatorio.");
        Objects.requireNonNull(usuarioEjecutor, "El usuario ejecutor es obligatorio.");
        final UUID correlationId = CorrelationIdContext.require();

        try {
            return JpaQueryExecutor.execute(
                    OP_CONSULTAR_SOPORTE,
                    "No fue posible consultar el soporte desde base de datos.",
                    () -> entityManager.createNativeQuery(SQL_CONSULTAR_SOPORTE, SpSoporteArchivoAutorizadoEntity.class)
                            .setParameter("idArchivoSoporte", fileId)
                            .setParameter("idCorrelacion", correlationId)
                            .setParameter("idUsuarioEjecutor", usuarioEjecutor)
                            .getResultList().stream()
                            .findFirst()
                            .map(fila -> toAutorizado((SpSoporteArchivoAutorizadoEntity) fila))
            );
        } catch (final DatabaseOperationException tecnico) {
            throw new SoporteMetadataNoDisponibleException("No fue posible consultar el soporte.", tecnico);
        }
    }

    @Override
    public List<SoporteBorradorVencido> consultarVencidos(final int maximoRegistros) {
        final UUID correlationId = CorrelationIdContext.require();
        try {
            return JpaQueryExecutor.execute(
                    OP_CONSULTAR_VENCIDOS,
                    "No fue posible consultar los soportes borrador vencidos desde base de datos.",
                    () -> entityManager.createNativeQuery(SQL_CONSULTAR_VENCIDOS, SpSoporteBorradorVencidoEntity.class)
                            .setParameter("idCorrelacion", correlationId)
                            // Sin @fechaReferenciaUtc: el SP usa su reloj (SYSUTCDATETIME()); el plazo sale de ARCHIVO/DIAS_DEPURACION_BORRADOR.
                            .setParameter("maximoRegistros", maximoRegistros)
                            .getResultList().stream()
                            .map(fila -> toVencido((SpSoporteBorradorVencidoEntity) fila))
                            .toList()
            );
        } catch (final DatabaseOperationException tecnico) {
            throw new SoporteMetadataNoDisponibleException("No fue posible consultar los soportes borrador vencidos.", tecnico);
        }
    }

    @Override
    public void marcarHuerfano(final UUID idArchivoSoporte) {
        marcarSoporte(OP_MARCAR_HUERFANO, SQL_MARCAR_HUERFANO, idArchivoSoporte, "La DB rechazo la marca de soporte huerfano.");
    }

    @Override
    public List<SoporteHuerfanoPendiente> consultarPendientesBorrado(final int maximoRegistros) {
        final UUID correlationId = CorrelationIdContext.require();
        try {
            return JpaQueryExecutor.execute(
                    OP_CONSULTAR_PENDIENTES_BORRADO,
                    "No fue posible consultar los soportes huerfanos pendientes de borrado desde base de datos.",
                    () -> entityManager.createNativeQuery(SQL_CONSULTAR_PENDIENTES_BORRADO, SpSoporteHuerfanoPendienteBorradoEntity.class)
                            .setParameter("idCorrelacion", correlationId)
                            .setParameter("maximoRegistros", maximoRegistros)
                            .getResultList().stream()
                            .map(fila -> toPendiente((SpSoporteHuerfanoPendienteBorradoEntity) fila))
                            .toList()
            );
        } catch (final DatabaseOperationException tecnico) {
            throw new SoporteMetadataNoDisponibleException("No fue posible consultar los soportes huerfanos pendientes de borrado.", tecnico);
        }
    }

    @Override
    public void marcarObjetoBorrado(final UUID idArchivoSoporte) {
        marcarSoporte(OP_MARCAR_OBJETO_BORRADO, SQL_MARCAR_OBJETO_BORRADO, idArchivoSoporte, "La DB rechazo la marca de objeto de soporte borrado.");
    }

    /** Comando de sistema por id de soporte (huerfano o borrado de objeto): mismas reglas de rechazo definitivo y fallo tecnico. */
    private void marcarSoporte(final String operacion, final String sql, final UUID idArchivoSoporte, final String mensajeRechazo) {
        Objects.requireNonNull(idArchivoSoporte, "El id del soporte es obligatorio.");
        final UUID correlationId = CorrelationIdContext.require();

        final Map<String, Object> parametros = new LinkedHashMap<>();
        parametros.put("idArchivoSoporte", idArchivoSoporte);
        parametros.put("idCorrelacion", correlationId);

        try {
            procedureExecutor.execute(operacion, sql, parametros, correlationId);
        } catch (final ApplicationException rechazo) {
            relanzarSiEsTransitorio(rechazo);
            // ARC_007 / ARC_008 (no elegible) o ARC_001 (inexistente): la DB respondio y no escribio nada.
            throw new SoporteMetadataRechazadaException(mensajeRechazo, rechazo);
        } catch (final DatabaseOperationException tecnico) {
            throw clasificarFalloTecnico(tecnico);
        }
    }

    /**
     * TD-007: un error nativo transitorio (interbloqueo 1205 o espera de bloqueo 1222) llega traducido como
     * {@code ERR_BD_NO_DISPONIBLE} (SERVICE_UNAVAILABLE). No es un rechazo de negocio: se relanza tal cual para que el cliente reciba
     * 503 con Retry-After en lugar de un 500 por envolverlo en {@link SoporteMetadataRechazadaException}.
     */
    private static void relanzarSiEsTransitorio(final ApplicationException rechazo) {
        final boolean transitorio = rechazo.getErrorDefinition()
                .map(definicion -> definicion.kind() == ErrorKind.SERVICE_UNAVAILABLE)
                .orElse(false);
        if (transitorio) {
            throw rechazo;
        }
    }

    private static SoporteBorradorVencido toVencido(final SpSoporteBorradorVencidoEntity fila) {
        return new SoporteBorradorVencido(fila.idArchivoSoporte(), fila.usuarioPropietario(), toUtcInstant(fila.fechaRegistroUtc()));
    }

    private static SoporteHuerfanoPendiente toPendiente(final SpSoporteHuerfanoPendienteBorradoEntity fila) {
        return new SoporteHuerfanoPendiente(fila.idArchivoSoporte(), fila.usuarioPropietario(), toUtcInstant(fila.fechaCambioEstadoUtc()));
    }

    private static RuntimeException clasificarFalloTecnico(final DatabaseOperationException tecnico) {
        // Transporte/timeout/contrato roto: el resultado en SQL es desconocido. Un SYS_001 del propio SP
        // (clasificado ERR_DB_SYSTEM_ERROR) ocurre tras su ROLLBACK, asi que es un rechazo definitivo.
        final boolean definitivo = tecnico.getErrorDefinition()
                .map(codigo -> DatabaseErrorCode.ERR_DB_UNCLASSIFIED.equals(codigo)
                        || DatabaseErrorCode.ERR_DB_SYSTEM_ERROR.equals(codigo)
                        || DatabaseErrorCode.ERR_DB_TECHNICAL_REJECTION.equals(codigo)
                        || DatabaseErrorCode.ERR_DB_CATALOG_INCONSISTENT.equals(codigo))
                .orElse(false);
        return definitivo
                ? new SoporteMetadataRechazadaException("La DB no registro el soporte.", tecnico)
                : new SoporteMetadataNoDisponibleException("No se pudo confirmar el registro del soporte.", tecnico);
    }

    private static SoporteArchivoAutorizado toAutorizado(final SpSoporteArchivoAutorizadoEntity fila) {
        return new SoporteArchivoAutorizado(
                fila.idArchivoSoporte(),
                EstadoSoporte.valueOf(fila.estado()),
                fila.nombreOriginal(),
                fila.tipoContenido(),
                fila.tamanioBytes(),
                fila.checksumSha256(),
                toUtcInstant(fila.fechaRegistroUtc()),
                toUtcInstant(fila.fechaAdjuncionUtc()),
                fila.idSolicitudRevisionAsistencia(),
                RelacionAcceso.valueOf(fila.relacionAcceso())
        );
    }

    /** DATETIME2(7) UTC sin zona -> Instant, sin pasar por la zona por defecto de la JVM. */
    static Instant toUtcInstant(final LocalDateTime utc) {
        return utc == null ? null : utc.toInstant(ZoneOffset.UTC);
    }
}
