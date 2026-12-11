package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.error;

import co.edu.uco.asistenciasuco.application.features.asistencia.exception.AsistenciaErrorCode;
import co.edu.uco.asistenciasuco.application.features.admin.exception.AdmisionEstudianteErrorCode;
import co.edu.uco.asistenciasuco.application.features.admin.exception.CatalogoErrorCode;
import co.edu.uco.asistenciasuco.application.features.admin.exception.DecanoErrorCode;
import co.edu.uco.asistenciasuco.application.features.admin.exception.FacultadErrorCode;
import co.edu.uco.asistenciasuco.application.features.admin.exception.ParametroErrorCode;
import co.edu.uco.asistenciasuco.application.exception.catalog.MensajeUsuarioErrorCode;
import co.edu.uco.asistenciasuco.application.features.decano.exception.CoordinadorErrorCode;
import co.edu.uco.asistenciasuco.application.features.revisioncancelacion.exception.RevisionCancelacionErrorCode;
import co.edu.uco.asistenciasuco.application.features.docente.exception.DocenteErrorCode;
import co.edu.uco.asistenciasuco.application.features.estudiante.exception.EstudianteErrorCode;
import co.edu.uco.asistenciasuco.application.features.festivos.exception.FestivoErrorCode;
import co.edu.uco.asistenciasuco.application.features.sesioncalendario.exception.CalendarioErrorCode;
import co.edu.uco.asistenciasuco.application.features.asistenciaqr.exception.AsistenciaQrErrorCode;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.exception.TomaAsistenciaErrorCode;
import co.edu.uco.asistenciasuco.application.features.grupo.exception.GrupoErrorCode;
import co.edu.uco.asistenciasuco.application.features.matriculaqr.exception.MatriculaQrErrorCode;
import co.edu.uco.asistenciasuco.application.features.sesion.exception.SesionErrorCode;
import co.edu.uco.asistenciasuco.application.features.tipoidentificacion.exception.TipoIdentificacionErrorCode;
import co.edu.uco.asistenciasuco.application.features.usuario.exception.UsuarioErrorCode;
import co.edu.uco.asistenciasuco.application.features.usuario.exception.VerificacionCorreoErrorCode;
import co.edu.uco.asistenciasuco.application.exception.ApplicationException;
import co.edu.uco.asistenciasuco.application.exception.business.ConflictException;
import co.edu.uco.asistenciasuco.application.exception.business.FeatureUnavailableException;
import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.exception.business.ResourceNotFoundException;
import co.edu.uco.asistenciasuco.application.exception.catalog.DependenciaErrorCode;
import co.edu.uco.asistenciasuco.application.exception.internal.InternalApplicationException;
import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import co.edu.uco.asistenciasuco.crosscutting.exception.ErrorDefinition;
import co.edu.uco.asistenciasuco.crosscutting.exception.catalog.CommonErrorCode;
import co.edu.uco.asistenciasuco.crosscutting.exception.catalog.SecurityErrorCode;
import co.edu.uco.asistenciasuco.crosscutting.util.TextHelper;
import co.edu.uco.asistenciasuco.crosscutting.sanitization.SensitiveDataSanitizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Traduce el contrato tecnico de SQL Server a excepciones semanticas de aplicacion.
 */
public final class DbExceptionTranslator {

    private static final Logger LOGGER = LoggerFactory.getLogger(DbExceptionTranslator.class);
    private static final Set<ErrorDefinition> FORBIDDEN_CODES = Set.of(
            AsistenciaErrorCode.ERR_ESTUDIANTE_NO_PERTENECE_SESION,
            SecurityErrorCode.FORBIDDEN,
            AsistenciaQrErrorCode.AQR_002,
            AsistenciaQrErrorCode.AQR_004,
            ParametroErrorCode.PRM_003,
            AdmisionEstudianteErrorCode.ADS_003,
            MensajeUsuarioErrorCode.KPI_001,
            MensajeUsuarioErrorCode.KPI_003,
            MensajeUsuarioErrorCode.KPI_004,
            // DEC-065 (1): el decano no resuelve la revision de cancelacion.
            RevisionCancelacionErrorCode.RCN_016
    );
    private static final Set<ErrorDefinition> NOT_FOUND_CODES = Set.of(
            UsuarioErrorCode.ERR_USUARIO_NO_EXISTE,
            VerificacionCorreoErrorCode.VCE_007,
            EstudianteErrorCode.ERR_ESTUDIANTE_NO_EXISTE,
            MensajeUsuarioErrorCode.EST_008,
            MensajeUsuarioErrorCode.REC_009,
            MensajeUsuarioErrorCode.GRUP_001,
            MensajeUsuarioErrorCode.VCE_004,
            MatriculaQrErrorCode.MQR_001,
            DocenteErrorCode.ERR_DOCENTE_NO_EXISTE,
            DocenteErrorCode.ERR_DOCENTE_NO_VINCULADO_PROGRAMA,
            GrupoErrorCode.ERR_GRUPO_NO_EXISTE,
            TipoIdentificacionErrorCode.ERR_TIPO_IDENTIFICACION_NO_EXISTE,
            SesionErrorCode.ERR_SESION_NO_EXISTE,
            AsistenciaErrorCode.ERR_RECLAMO_NO_EXISTE,
            CatalogoErrorCode.TPR_001,
            CatalogoErrorCode.ARE_001,
            FestivoErrorCode.FES_007,
            ParametroErrorCode.PRM_002,
            TomaAsistenciaErrorCode.TOM_001,
            AsistenciaQrErrorCode.AQR_001,
            AsistenciaQrErrorCode.AQR_010,
            RevisionCancelacionErrorCode.RCN_001,
            CommonErrorCode.RESOURCE_NOT_FOUND
    );
    private static final Set<ErrorDefinition> CONFLICT_CODES = Set.of(
            UsuarioErrorCode.ERR_UNICIDAD_CORREO,
            UsuarioErrorCode.ERR_UNICIDAD_DOCUMENTO,
            UsuarioErrorCode.ERR_IDENTIDAD_USUARIO_CONFLICTO,
            VerificacionCorreoErrorCode.VCE_005,
            GrupoErrorCode.ERR_CUPO_SUPERADO,
            GrupoErrorCode.ERR_CRUCE_HORARIO_ESTUDIANTE,
            GrupoErrorCode.ERR_CRUCE_HORARIO_DOCENTE,
            GrupoErrorCode.ERR_MATRICULA_DUPLICADA,
            GrupoErrorCode.ERR_GRUPO_NO_HABILITADO,
            AsistenciaErrorCode.ERR_RECLAMO_YA_RESUELTO,
            AsistenciaErrorCode.ERR_RECLAMO_ASISTENCIA_NO_JUSTIFICABLE,
            AsistenciaErrorCode.ERR_RECLAMO_SIN_DETALLE_ASISTENCIA,
            AdmisionEstudianteErrorCode.ADS_002,
            AdmisionEstudianteErrorCode.ADS_004,
            AsistenciaErrorCode.ERR_PLAZO_JUSTIFICACION_VENCIDO,
            UsuarioErrorCode.ERR_USUARIO_INACTIVO,
            EstudianteErrorCode.ERR_ESTUDIANTE_INACTIVO,
            DocenteErrorCode.ERR_DOCENTE_INACTIVO,
            DocenteErrorCode.ERR_DOCENTE_YA_REGISTRADO,
            CoordinadorErrorCode.COO_001,
            CoordinadorErrorCode.COO_004,
            CoordinadorErrorCode.COO_005,
            DecanoErrorCode.DEC_002,
            DecanoErrorCode.DEC_020,
            DecanoErrorCode.DEC_021,
            FacultadErrorCode.FAC_002,
            FacultadErrorCode.FAC_003,
            FacultadErrorCode.FAC_004,
            CatalogoErrorCode.TPR_002,
            CatalogoErrorCode.ARE_002,
            // HU074: conservar los códigos y el 409 de asignatura compartida, inactivación y uso inactivo.
            CatalogoErrorCode.ASI_006,
            CatalogoErrorCode.ASI_009,
            CatalogoErrorCode.ASI_010,
            DocenteErrorCode.ERR_PERSONA_YA_REGISTRADA,
            DocenteErrorCode.ERR_DOCENTE_YA_VINCULADO_PROGRAMA,
            DocenteErrorCode.ERR_DOCENTE_SIN_VINCULO_ACTIVO,
            AsistenciaErrorCode.ERR_SESION_NO_INICIADA,
            AsistenciaErrorCode.ERR_SESION_CERRADA,
            AsistenciaErrorCode.ERR_SESION_HORARIO_INDETERMINADO,
            // CULM-001 B.1: sesion cancelada (lote) y rechazos de la cancelacion HU047.
            AsistenciaErrorCode.ERR_SESION_CANCELADA,
            SesionErrorCode.SES_011,
            SesionErrorCode.SES_012,
            SesionErrorCode.SES_016,
            SesionErrorCode.SES_018,
            // DEC-065 (2): solicitud de sesion extraordinaria pendiente, ya resuelta o inexistente.
            SesionErrorCode.SES_023,
            SesionErrorCode.SES_024,
            SesionErrorCode.SES_025,
            SesionErrorCode.SES_031,
            TomaAsistenciaErrorCode.TOM_003,
            TomaAsistenciaErrorCode.TOM_004,
            TomaAsistenciaErrorCode.TOM_012,
            TomaAsistenciaErrorCode.TOM_013,
            SesionErrorCode.SES_034,
            SesionErrorCode.SES_038,
            AsistenciaErrorCode.REV_007,
            AsistenciaErrorCode.REV_031,
            AsistenciaErrorCode.REV_032,
            AsistenciaErrorCode.ERR_TOMA_NO_RECLAMABLE,
            AsistenciaErrorCode.ERR_RECLAMO_TOMA_DUPLICADO,
            AsistenciaErrorCode.ERR_APROBACION_PRESENTE_SIN_TOMA,
            AsistenciaQrErrorCode.AQR_003,
            AsistenciaQrErrorCode.AQR_005,
            AsistenciaQrErrorCode.AQR_006,
            ParametroErrorCode.PRM_008,
            ParametroErrorCode.PRM_010,
            ParametroErrorCode.PRM_012,
            ParametroErrorCode.AUD_001,
            // HU026C: revision de cancelacion por inasistencia (estado, matricula, umbral, cierre, resolutor y proponente).
            RevisionCancelacionErrorCode.RCN_004,
            RevisionCancelacionErrorCode.RCN_005,
            RevisionCancelacionErrorCode.RCN_006,
            RevisionCancelacionErrorCode.RCN_012,
            RevisionCancelacionErrorCode.RCN_013,
            RevisionCancelacionErrorCode.RCN_014,
            // A1 (decision 5B): limite de repropuestas de una cancelacion rechazada.
            RevisionCancelacionErrorCode.RCN_017,
            // FIX-CIERRE-002: cierre masivo de un periodo que aun no termino.
            MensajeUsuarioErrorCode.PER_007,
            // DEC-078: grupo compartido por varios programas, el estudiante debe elegir el suyo.
            MatriculaQrErrorCode.MQR_008,
            // VAL-pendientes-john PRU-15: operacion sobre un periodo cerrado y segundo cierre.
            MensajeUsuarioErrorCode.PER_008,
            MensajeUsuarioErrorCode.PER_009,
            // SES-GEN-01: reglas del horario del grupo, asignatura/periodo no disponibles y hora local inexistente.
            MensajeUsuarioErrorCode.HOR_006,
            MensajeUsuarioErrorCode.HOR_009,
            MensajeUsuarioErrorCode.ASI_014,
            MensajeUsuarioErrorCode.GRUP_003,
            MensajeUsuarioErrorCode.GRUP_004,
            MensajeUsuarioErrorCode.SES_006,
            MensajeUsuarioErrorCode.EST_003,
            MensajeUsuarioErrorCode.VCE_003,
            MensajeUsuarioErrorCode.ACT_002,
            MensajeUsuarioErrorCode.PER_012,
            MensajeUsuarioErrorCode.PER_010,
            MensajeUsuarioErrorCode.SES_005,
            // DEC-081: receso academico (festivo, repetido, periodo cerrado y dia ya aplicado).
            MensajeUsuarioErrorCode.REC_005,
            MensajeUsuarioErrorCode.REC_006,
            MensajeUsuarioErrorCode.REC_007,
            MensajeUsuarioErrorCode.REC_010,
            DatabaseErrorCode.ARC_007,
            DatabaseErrorCode.SES_032,
            CommonErrorCode.CONFLICT
    );
    private static final Set<ErrorDefinition> VALIDATION_CODES = Set.of(
            UsuarioErrorCode.ERR_NOMBRE_PERSONA_INVALIDO,
            UsuarioErrorCode.ERR_PASSWORD_POLITICA_INVALIDA,
            VerificacionCorreoErrorCode.VCE_001,
            VerificacionCorreoErrorCode.VCE_002,
            AsistenciaErrorCode.ERR_ESTADO_ASISTENCIA_INVALIDO,
            AsistenciaErrorCode.ERR_ACCION_REVISION_INVALIDA,
            // CULM-001 D.2: categoria y soportes del reclamo (REV_021..REV_024)
            AsistenciaErrorCode.ERR_CATEGORIA_JUSTIFICACION_INVALIDA,
            AsistenciaErrorCode.ERR_SOPORTE_OBLIGATORIO_CATEGORIA,
            AsistenciaErrorCode.ERR_MAXIMO_SOPORTES_RECLAMO,
            AsistenciaErrorCode.ERR_SOPORTE_RECLAMO_DUPLICADO,
            AsistenciaErrorCode.ERR_RESULTADO_APROBACION_INVALIDO,
            DocenteErrorCode.ERR_MODO_VINCULACION_INVALIDO,
            DocenteErrorCode.ERR_BUSQUEDA_CANDIDATOS_CORTA,
            SesionErrorCode.SES_017,
            // DEC-073 (migracion 42): reglas de formularios que tambien valida la BD (400).
            SesionErrorCode.SES_028,
            SesionErrorCode.SES_029,
            SesionErrorCode.SES_030,
            SesionErrorCode.SES_035,
            SesionErrorCode.SES_036,
            SesionErrorCode.SES_037,
            AsistenciaErrorCode.REV_030,
            VerificacionCorreoErrorCode.VCE_008,
            AsistenciaErrorCode.ERR_RESPUESTA_RECLAMO_LONGITUD_INVALIDA,
            CatalogoErrorCode.ASI_008,
            GrupoErrorCode.ERR_CODIGO_GRUPO_INVALIDO,
            // CULM-001 B.1: motivo de cancelacion y datos de festivos.
            SesionErrorCode.SES_013,
            SesionErrorCode.SES_019,
            SesionErrorCode.SES_021,
            RevisionCancelacionErrorCode.RCN_002,
            RevisionCancelacionErrorCode.RCN_003,
            CalendarioErrorCode.CAL_001,
            FestivoErrorCode.FES_001,
            FestivoErrorCode.FES_002,
            FestivoErrorCode.FES_004,
            FestivoErrorCode.FES_006,
            TomaAsistenciaErrorCode.TOM_002,
            AsistenciaQrErrorCode.AQR_007,
            ParametroErrorCode.PRM_004,
            ParametroErrorCode.PRM_005,
            ParametroErrorCode.PRM_006,
            ParametroErrorCode.PRM_007,
            ParametroErrorCode.PRM_017,
            ParametroErrorCode.PRM_009,
            ParametroErrorCode.AUD_002,
            AdmisionEstudianteErrorCode.ADS_005,
            AdmisionEstudianteErrorCode.ADS_006,
            MensajeUsuarioErrorCode.EST_009,
            MensajeUsuarioErrorCode.PLA_007,
            MensajeUsuarioErrorCode.EST_010,
            MensajeUsuarioErrorCode.EST_011,
            MensajeUsuarioErrorCode.INST_001,
            MatriculaQrErrorCode.MQR_007,
            // SES-GEN-01: duracion y ventana de la franja, horas de la materia y duracion del periodo (400).
            MensajeUsuarioErrorCode.HOR_007,
            MensajeUsuarioErrorCode.HOR_008,
            MensajeUsuarioErrorCode.ASI_013,
            MensajeUsuarioErrorCode.PER_011,
            MensajeUsuarioErrorCode.PER_013,
            // DEC-081: fecha fuera del periodo, no futura y motivo invalido.
            MensajeUsuarioErrorCode.REC_003,
            MensajeUsuarioErrorCode.REC_004,
            MensajeUsuarioErrorCode.REC_008,
            DatabaseErrorCode.SES_033,
            CommonErrorCode.VALIDATION_ERROR
    );

    /** Codigos cuyo mensaje de usuario trae parametros del catalogo (fecha limite, categoria, maximo de soportes). */
    private static final Set<ErrorDefinition> CODIGOS_CON_MENSAJE_DE_LA_DB = Set.of(
            AsistenciaErrorCode.ERR_PLAZO_JUSTIFICACION_VENCIDO,
            AsistenciaErrorCode.ERR_SOPORTE_OBLIGATORIO_CATEGORIA,
            AsistenciaErrorCode.ERR_MAXIMO_SOPORTES_RECLAMO,
            TomaAsistenciaErrorCode.TOM_012,
            // E2E P2: los textos de la DB llevan fechas, minutos y la espera.
            TomaAsistenciaErrorCode.TOM_013,
            SesionErrorCode.SES_035,
            SesionErrorCode.SES_036,
            SesionErrorCode.SES_037,
            // FIX-CIERRE-002: la BD sustituye la fecha de fin del periodo en el mensaje.
            MensajeUsuarioErrorCode.PER_007,
            // VAL-pendientes-john PRU-15: la BD sustituye el nombre del periodo (PER_008) y la fecha del primer cierre (PER_009).
            MensajeUsuarioErrorCode.PER_008,
            MensajeUsuarioErrorCode.PER_009,
            // Migracion 63: la BD sustituye el minimo y el maximo del catalogo de semestres (EST_009).
            MensajeUsuarioErrorCode.EST_009,
            MensajeUsuarioErrorCode.PLA_007,
            // DEC-073: la BD sustituye el dominio, los limites del parametro y el maximo de creditos vigentes.
            VerificacionCorreoErrorCode.VCE_008,
            AsistenciaErrorCode.ERR_RESPUESTA_RECLAMO_LONGITUD_INVALIDA,
            CatalogoErrorCode.ASI_008,
            // E2E H-21: la BD sustituye el maximo de horas de SESION/DURACION_MAXIMA_HORAS.
            SesionErrorCode.SES_030,
            // SES-GEN-01: la BD sustituye horas, franja, estudiantes, tope, nombre del periodo y fecha de fin calculada.
            MensajeUsuarioErrorCode.HOR_006,
            MensajeUsuarioErrorCode.HOR_007,
            MensajeUsuarioErrorCode.HOR_008,
            MensajeUsuarioErrorCode.HOR_009,
            CatalogoErrorCode.ASI_010,
            MensajeUsuarioErrorCode.ASI_013,
            MensajeUsuarioErrorCode.ASI_014,
            MensajeUsuarioErrorCode.PER_012,
            MensajeUsuarioErrorCode.EST_010,
            MensajeUsuarioErrorCode.EST_011,
            MensajeUsuarioErrorCode.PER_010,
            MensajeUsuarioErrorCode.PER_011,
            MensajeUsuarioErrorCode.PER_013,
            MensajeUsuarioErrorCode.SES_005,
            // DEC-081: la BD sustituye fechas, nombre del periodo, longitud maxima, festivo y clases canceladas.
            MensajeUsuarioErrorCode.REC_003,
            MensajeUsuarioErrorCode.REC_005,
            MensajeUsuarioErrorCode.REC_007,
            MensajeUsuarioErrorCode.REC_008,
            MensajeUsuarioErrorCode.REC_010
    );

    /**
     * H-29: DBCODE de negocio clasificados como {@code CONFLICT} cuyo mensaje de usuario es propio del catalogo (periodo con grupos,
     * nombre o codigo repetido, semestre con asignaturas, plan duplicado, programa). Conservan el codigo publico CONFLICT y entregan
     * el texto institucional que resolvio la BD en lugar del generico. VAL_006 no esta: su texto de catalogo es el del correo duplicado.
     */
    private static final Set<String> DBCODES_CONFLICTO_CON_MENSAJE_DE_LA_DB = Set.of(
            "ASI_002", "ASI_003", "ASI_005",
            "PER_003", "PER_004",
            "PLA_003", "PLA_005", "PLA_006",
            "GEN_003",
            "PROG_002", "PROG_003", "PROG_005", "PROG_007", "PROG_008", "PROG_009"
    );

    private static final Map<Set<ErrorDefinition>, ExceptionFactory> EXCEPTION_BY_CODES = Map.of(
            FORBIDDEN_CODES, ForbiddenException::new,
            NOT_FOUND_CODES, ResourceNotFoundException::new,
            CONFLICT_CODES, ConflictException::new,
            VALIDATION_CODES, ValidationException::new
    );

    private DbExceptionTranslator() {
    }

    /** HU074: extrae el DBCODE que un SP publica también en su resultado exitoso. */
    public static Optional<String> dbCodeOf(final String technicalMessage) {
        return DbTechnicalError.parse(technicalMessage).map(DbTechnicalError::codigo);
    }

    /**
     * CULM-001 A.2-9: traduce un codigo DBCODE de un SP de consulta (lanzado con {@code THROW}) con la misma tabla de
     * {@link DbFailureClassifier} que los comandos. Vacio si el codigo no esta clasificado (sigue siendo fallo tecnico).
     */
    public static Optional<RuntimeException> translateDbCode(final String dbCode, final String operation) {
        if (TextHelper.isNullOrBlank(dbCode)) {
            return Optional.empty();
        }
        final ErrorDefinition code = DbFailureClassifier.classify(null, "DBCODE=" + dbCode.strip() + "|", operation);
        if (DatabaseErrorCode.FEATURE_UNAVAILABLE.equals(code)) {
            return Optional.of(new FeatureUnavailableException(code.defaultMessage()));
        }
        for (final Map.Entry<Set<ErrorDefinition>, ExceptionFactory> entry : EXCEPTION_BY_CODES.entrySet()) {
            if (entry.getKey().contains(code)) {
                return Optional.of(entry.getValue().create(code));
            }
        }
        return Optional.empty();
    }

    /**
     * TD-007: los SP de lectura relanzan el error nativo de SQL Server con su numero intacto. Se clasifica por
     * {@link SQLException#getErrorCode()} (nunca por el texto) recorriendo la cadena de causas y de {@code getNextException()} con
     * proteccion contra ciclos; vacio si el numero no se conoce (sigue siendo un fallo tecnico). Cada traduccion se registra en ERROR
     * con el numero: un error nativo siempre es un fallo inesperado de la BD aunque el cliente reciba 4xx o 503.
     */
    public static Optional<RuntimeException> translateNativeError(final Throwable exception) {
        for (final Throwable actual : ThrowableChain.of(exception)) {
            if (actual instanceof SQLException sql) {
                final RuntimeException traducida = translateNativeNumber(sql.getErrorCode(), exception);
                if (traducida != null) {
                    LOGGER.error("Error nativo de SQL Server traducido. nativeNumber={}, sqlState={}, causa={}",
                            sql.getErrorCode(), sql.getSQLState(), SensitiveDataSanitizer.sanitizeForLog(sql.getMessage()));
                    return Optional.of(traducida);
                }
            }
        }
        return Optional.empty();
    }

    private static RuntimeException translateNativeNumber(final int number, final Throwable original) {
        return switch (number) {
            // Clave unica / PK duplicada (2627, 2601) y violacion de FK o CHECK (547): conflicto con codigo propio de origen nativo.
            case 2627, 2601, 547 -> new ConflictException(CommonErrorCode.ERR_DB_CONFLICTO_NATIVO);
            // Interbloqueo con esta peticion como victima (1205) o tiempo de espera de un bloqueo (1222): reintentable.
            case 1205, 1222 -> InternalApplicationException.servicioNoDisponible(DependenciaErrorCode.ERR_BD_NO_DISPONIBLE, original);
            // Zona horaria invalida en AT TIME ZONE: configuracion de la BD, fallo tecnico clasificado.
            case 9820 -> InternalApplicationException.tecnico(DatabaseErrorCode.ERR_DB_NATIVE_CONFIGURATION, original);
            // Cadena o dato binario truncado: 8152, y 2628 con el nivel de compatibilidad 160.
            case 8152, 2628 -> new ValidationException(CommonErrorCode.VALIDATION_ERROR);
            default -> null;
        };
    }

    public static void throwIfFailed(
            final boolean successful,
            final String userMessage,
            final String technicalMessage,
            final String correlationId,
            final String operation
    ) {
        if (successful) {
            return;
        }

        final ErrorDefinition code = DbFailureClassifier.classify(userMessage, technicalMessage, operation);
        logFailedResult(code, userMessage, technicalMessage, correlationId, operation);

        if (DatabaseErrorCode.FEATURE_UNAVAILABLE.equals(code)) {
            throw new FeatureUnavailableException(code.defaultMessage());
        }

        // TD-007: SYS_001 trae el numero del error nativo como campo estructurado; se usa la misma tabla que en los SP de lectura.
        if (DatabaseErrorCode.ERR_DB_SYSTEM_ERROR.equals(code)) {
            DbTechnicalError.parse(technicalMessage).map(DbTechnicalError::numeroNativo)
                    .filter(java.util.OptionalInt::isPresent)
                    .map(numero -> translateNativeNumber(numero.getAsInt(), null))
                    .ifPresent(traducida -> {
                        throw traducida;
                    });
        }

        // CULM-001 D.1/D.2: el mensaje de usuario de REV_020 (ultima fecha local admitida), REV_022 (categoria) y REV_023 (maximo)
        // lleva parametros del catalogo; se conserva el texto institucional que armo la DB en lugar del texto fijo del codigo.
        final ErrorDefinition efectivo = conMensajeDeUsuario(code, userMessage, technicalMessage);
        for (final Map.Entry<Set<ErrorDefinition>, ExceptionFactory> entry : EXCEPTION_BY_CODES.entrySet()) {
            if (entry.getKey().contains(code)) {
                throw entry.getValue().create(efectivo);
            }
        }

        throw new DatabaseOperationException(code);
    }

    private static ErrorDefinition conMensajeDeUsuario(final ErrorDefinition code, final String userMessage, final String technicalMessage) {
        final boolean conflictoDeNegocio = CommonErrorCode.CONFLICT.equals(code)
                && dbCodeOf(technicalMessage).filter(DBCODES_CONFLICTO_CON_MENSAJE_DE_LA_DB::contains).isPresent();
        if (!(CODIGOS_CON_MENSAJE_DE_LA_DB.contains(code) || conflictoDeNegocio) || TextHelper.isNullOrBlank(userMessage)) {
            return code;
        }
        return new MensajeDeUsuarioDefinition(code, userMessage.strip());
    }

    /** Mismo codigo y tipo que {@code base}, con el mensaje institucional que resolvio la DB para esta solicitud. */
    private record MensajeDeUsuarioDefinition(ErrorDefinition base, String mensaje) implements ErrorDefinition {

        @Override
        public String code() {
            return base.code();
        }

        @Override
        public String defaultMessage() {
            return mensaje;
        }

        @Override
        public co.edu.uco.asistenciasuco.crosscutting.exception.ErrorKind kind() {
            return base.kind();
        }
    }

    private static void logFailedResult(
            final ErrorDefinition internalCode,
            final String userMessage,
            final String technicalMessage,
            final String correlationId,
            final String operation
    ) {
        final String normalizedOperation = TextHelper.isNullOrBlank(operation) ? "unknown" : operation;
        // TD-007: todo SYS_001 (error nativo de un SP de comando) es un fallo inesperado de la BD aunque se traduzca a 4xx/503: ERROR.
        if (DatabaseErrorCode.ERR_DB_UNCLASSIFIED.equals(internalCode) || DatabaseErrorCode.ERR_DB_SYSTEM_ERROR.equals(internalCode)) {
            LOGGER.error(
                    "SQL operation failed. operation={}, correlationId={}, dbCode={}, userMessage={}, technicalMessage={}",
                    normalizedOperation,
                    SensitiveDataSanitizer.sanitizeForLog(correlationId, 80),
                    internalCode.code(),
                    SensitiveDataSanitizer.sanitizeForLog(userMessage),
                    SensitiveDataSanitizer.sanitizeForLog(technicalMessage)
            );
            return;
        }
        LOGGER.warn(
                "SQL operation rejected. operation={}, correlationId={}, dbCode={}, userMessage={}, technicalMessage={}",
                normalizedOperation,
                SensitiveDataSanitizer.sanitizeForLog(correlationId, 80),
                internalCode.code(),
                SensitiveDataSanitizer.sanitizeForLog(userMessage),
                SensitiveDataSanitizer.sanitizeForLog(technicalMessage)
        );
    }

    @FunctionalInterface
    private interface ExceptionFactory {

        ApplicationException create(ErrorDefinition code);
    }
}
