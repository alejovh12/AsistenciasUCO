package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.error;



import co.edu.uco.asistenciasuco.application.exception.business.ConflictException;
import co.edu.uco.asistenciasuco.application.exception.business.FeatureUnavailableException;
import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.exception.business.ResourceNotFoundException;
import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import co.edu.uco.asistenciasuco.application.features.asistencia.exception.AsistenciaErrorCode;
import co.edu.uco.asistenciasuco.application.features.docente.exception.DocenteErrorCode;
import co.edu.uco.asistenciasuco.application.features.estudiante.exception.EstudianteErrorCode;
import co.edu.uco.asistenciasuco.application.features.grupo.exception.GrupoErrorCode;
import co.edu.uco.asistenciasuco.application.features.usuario.exception.UsuarioErrorCode;
import co.edu.uco.asistenciasuco.crosscutting.exception.ErrorDefinition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DbExceptionTranslatorTest {

    private static final String USER_MESSAGE = "Mensaje publico.";
    private static final String TECHNICAL_MESSAGE = "SQLException password token stackTrace";
    private static final String CORRELATION_ID = "93641bab-e3cd-485c-b275-47e7b731e18c";
    private static final String OPERATION = "operacionPrueba";
    private static final String SAFE_INTERNAL_MESSAGE =
            "Ocurrio un error interno. Utilice el codigo de seguimiento para soporte.";

    @ParameterizedTest
    @CsvSource({"SEC_001", "SEC_002", "EST_004"})
    void dbcode_de_autorizacion_lanza_forbidden_semantico(final String dbCode) {
        final ForbiddenException exception = assertThrows(
                ForbiddenException.class,
                () -> translateFailure(
                        "mensaje humano que no clasifica",
                        "DBCODE=" + dbCode + "|detalle arbitrario y mutable",
                        "registrarAsistenciasSesion"
                )
        );

        assertEquals("FORBIDDEN", exception.getCode());
    }

    @ParameterizedTest
    @CsvSource({"ATT_001", "ATT_002", "ATT_003", "GEN_002", "RC_001", "SES_004"})
    void dbcode_de_validacion_lanza_validation_semantico(final String dbCode) {
        final ValidationException exception = assertThrows(
                ValidationException.class,
                () -> translateFailure(
                        "mensaje humano que no clasifica",
                        "DBCODE=" + dbCode + "|detalle arbitrario y mutable",
                        "registrarAsistenciasSesion"
                )
        );

        assertEquals("VALIDATION_ERROR", exception.getCode());
    }

    @Test
    void dbcode_ses_001_lanza_not_found_semantico() {
        final ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> translateFailure("irrelevante", "DBCODE=SES_001|detalle", "consultarSesion")
        );

        assertEquals("RESOURCE_NOT_FOUND", exception.getCode());
    }

    @Test
    void dbcode_ses_003_lanza_feature_unavailable_y_nunca_simula_exito() {
        final FeatureUnavailableException exception = assertThrows(
                FeatureUnavailableException.class,
                () -> translateFailure("irrelevante", "DBCODE=SES_003|detalle", "cerrarSesion")
        );

        assertEquals("FEATURE_UNAVAILABLE", exception.getCode());
    }

    @ParameterizedTest
    @CsvSource({
            "ERR_CUPO_SUPERADO, ERR_CUPO_SUPERADO",
            "ERR_MATRICULA_DUPLICADA, ERR_MATRICULA_DUPLICADA",
            "ERR_GRUPO_NO_HABILITADO, ERR_GRUPO_NO_HABILITADO"
    })
    void dbcode_de_conflicto_de_grupo_lanza_conflict_semantico(final String dbCode, final String expectedCode) {
        final ConflictException exception = assertThrows(
                ConflictException.class,
                () -> translateFailure(
                        "mensaje humano",
                        "DBCODE=" + dbCode + "|detalle grupo",
                        "registrarEstudianteEnGrupo"
                )
        );

        assertEquals(expectedCode, exception.getCode());
    }

    @Test
    void dbcode_cupo_grupo_invalido_lanza_validation_semantico() {
        final ValidationException exception = assertThrows(
                ValidationException.class,
                () -> translateFailure("irrelevante", "DBCODE=ERR_CUPO_GRUPO_INVALIDO|detalle", OPERATION)
        );

        assertEquals("VALIDATION_ERROR", exception.getCode());
    }

    @Test
    void dbcode_cupo_inferior_ocupacion_lanza_conflict_semantico() {
        final ConflictException exception = assertThrows(
                ConflictException.class,
                () -> translateFailure("irrelevante", "DBCODE=ERR_CUPO_INFERIOR_OCUPACION|detalle", OPERATION)
        );

        assertEquals("CONFLICT", exception.getCode());
    }

    @Test
    void dbcode_programa_facultad_inconsistente_lanza_validation_semantico() {
        final ValidationException exception = assertThrows(
                ValidationException.class,
                () -> translateFailure("irrelevante", "DBCODE=ERR_PROGRAMA_FACULTAD_INCONSISTENTE|detalle", OPERATION)
        );

        assertEquals("VALIDATION_ERROR", exception.getCode());
    }

    @Test
    void dbcode_de_grupo_no_existe_lanza_resource_not_found() {
        final ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> translateFailure(
                        "mensaje humano",
                        "DBCODE=ERR_GRUPO_NO_EXISTE|detalle grupo inexistente",
                        "consultarGrupo"
                )
        );

        assertEquals("ERR_GRUPO_NO_EXISTE", exception.getCode());
    }

    @Test
    void cambiar_completamente_detalle_de_dbcode_no_cambia_clasificacion() {
        final ForbiddenException first = assertThrows(
                ForbiddenException.class,
                () -> translateFailure("usuario", "DBCODE=SEC_001|texto A", OPERATION)
        );
        final ForbiddenException second = assertThrows(
                ForbiddenException.class,
                () -> translateFailure(
                        "sesion no existe y correo duplicado",
                        "DBCODE=SEC_001|cualquier texto completamente distinto",
                        OPERATION
                )
        );

        assertEquals(first.getClass(), second.getClass());
        assertEquals(first.getCode(), second.getCode());
        assertEquals("FORBIDDEN", second.getCode());
    }

    @ParameterizedTest
    @CsvSource({
            "USU_001, ERR_USUARIO_NO_EXISTE",
            "EST_001, ERR_ESTUDIANTE_NO_EXISTE"
    })
    void dbcode_formal_de_inexistencia_lanza_not_found_con_codigo_especifico(final String dbCode, final String expectedCode) {
        final ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> translateFailure("irrelevante", "DBCODE=" + dbCode + "|detalle", OPERATION)
        );

        assertEquals(expectedCode, exception.getCode());
    }

    @ParameterizedTest
    @CsvSource({"PROG_001", "PER_001"})
    void dbcode_formal_de_programa_y_periodo_lanza_resource_not_found(final String dbCode) {
        final ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> translateFailure("irrelevante", "DBCODE=" + dbCode + "|detalle", OPERATION)
        );

        assertEquals("RESOURCE_NOT_FOUND", exception.getCode());
    }

    @ParameterizedTest
    @CsvSource({
            "IDN_001, ERR_IDENTIDAD_USUARIO_CONFLICTO",
            "ERR_UNICIDAD_DOCUMENTO, ERR_UNICIDAD_DOCUMENTO",
            "USU_002, ERR_USUARIO_INACTIVO",
            "HOR_001, ERR_CRUCE_HORARIO_ESTUDIANTE",
            "HOR_002, ERR_CRUCE_HORARIO_DOCENTE",
            "VAL_006, CONFLICT",
            "HOR_005, CONFLICT",
            "GEN_003, CONFLICT"
    })
    void dbcode_formal_de_conflicto_lanza_conflict_con_codigo_especifico(final String dbCode, final String expectedCode) {
        final ConflictException exception = assertThrows(
                ConflictException.class,
                () -> translateFailure("irrelevante", "DBCODE=" + dbCode + "|detalle", OPERATION)
        );

        assertEquals(expectedCode, exception.getCode());
    }

    @ParameterizedTest
    @CsvSource({"PLA_001", "VAL_001", "VAL_002", "VAL_003", "VAL_004", "VAL_005", "HOR_003", "HOR_004"})
    void dbcode_formal_de_validacion_ampliado_lanza_validation_exception(final String dbCode) {
        final ValidationException exception = assertThrows(
                ValidationException.class,
                () -> translateFailure("irrelevante", "DBCODE=" + dbCode + "|detalle", OPERATION)
        );

        assertEquals("VALIDATION_ERROR", exception.getCode());
    }

    @ParameterizedTest
    @CsvSource({
            "CAT_001, ERR_DB_CATALOG_INCONSISTENT",
            "SYS_001, ERR_DB_SYSTEM_ERROR",
            "GEN_001, ERR_DB_UNCLASSIFIED"
    })
    void dbcode_formal_tecnico_o_ambiguo_lanza_database_operation_exception(final String dbCode, final String expectedCode) {
        final DatabaseOperationException exception = assertThrows(
                DatabaseOperationException.class,
                () -> translateFailure("irrelevante", "DBCODE=" + dbCode + "|detalle", OPERATION)
        );

        assertEquals(expectedCode, exception.getCode());
    }

    @Test
    void gen_001_no_se_convierte_en_404_falso_en_una_operacion_desconocida_aunque_el_texto_lo_sugiera() {
        final DatabaseOperationException exception = assertThrows(
                DatabaseOperationException.class,
                () -> translateFailure(
                        "El tipo de identificacion seleccionado no existe en el sistema.",
                        "DBCODE=GEN_001|tipo de identificacion no existe en uv_tipo_identificacion",
                        "operacionDesconocida"
                )
        );

        assertEquals("ERR_DB_UNCLASSIFIED", exception.getCode());
    }

    /** E2E V2B-124/213: el alta de un alumno nuevo con un tipo de identificacion inexistente es 404 con el texto de la BD, no un 500. */
    @Test
    void gen_001_en_la_matricula_de_un_alumno_nuevo_es_404_con_el_texto_de_la_base() {
        final ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> translateFailure(
                        "El tipo de identificacion seleccionado no existe en el sistema.",
                        "DBCODE=GEN_001|tipo de identificacion no existe en uv_tipo_identificacion",
                        "registrarEstudianteEnGrupo"
                )
        );

        assertEquals("RESOURCE_NOT_FOUND", exception.getErrorDefinition().orElseThrow().code());
    }

    @Test
    void val_007_en_crear_usuario_es_politica_de_password_invalida() {
        final ValidationException exception = assertThrows(
                ValidationException.class,
                () -> translateFailure("irrelevante", "DBCODE=VAL_007|detalle", "crearUsuario")
        );

        assertEquals("ERR_PASSWORD_POLITICA_INVALIDA", exception.getCode());
    }

    @Test
    void val_007_en_resolver_solicitud_revision_es_forbidden() {
        final ForbiddenException exception = assertThrows(
                ForbiddenException.class,
                () -> translateFailure("irrelevante", "DBCODE=VAL_007|detalle", "resolverSolicitudRevisionAsistencia")
        );

        assertEquals("FORBIDDEN", exception.getCode());
    }

    @Test
    void val_007_en_operacion_desconocida_falla_cerrado() {
        final DatabaseOperationException exception = assertThrows(
                DatabaseOperationException.class,
                () -> translateFailure("irrelevante", "DBCODE=VAL_007|detalle", OPERATION)
        );

        assertEquals("ERR_DB_UNCLASSIFIED", exception.getCode());
    }

    @Test
    void dbcode_desconocido_falla_cerrado_y_no_se_convierte_en_validacion_por_el_detalle() {
        final DatabaseOperationException exception = assertThrows(
                DatabaseOperationException.class,
                () -> translateFailure(
                        "estado de asistencia invalido",
                        "DBCODE=NUEVO_999|estado de asistencia y razon de causa",
                        OPERATION
                )
        );

        assertEquals("ERR_DB_UNCLASSIFIED", exception.getCode());
    }

    @Test
    void dbcode_malformado_falla_cerrado_y_no_se_clasifica_por_el_texto() {
        final DatabaseOperationException exception = assertThrows(
                DatabaseOperationException.class,
                () -> translateFailure(
                        "El correo ya existe.",
                        "DBCODE=SEC-001|detalle malformado",
                        OPERATION
                )
        );

        assertEquals("ERR_DB_UNCLASSIFIED", exception.getCode());
    }

    /**
     * TD-007: se retiro el respaldo heuristico por texto. Estos mensajes (los que antes resolvia la heuristica) ya no se
     * clasifican sin DBCODE: la BD publica el codigo y el fallo sin el es tecnico (500, ERR_DB_UNCLASSIFIED).
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "El correo ya existe.|detalle tecnico antiguo|operacionPrueba",
            "Usted ya se encuentra registrado o matriculado en este grupo.|detalle|operacionPrueba",
            "No hay cupos disponibles para el grupo.|detalle|operacionPrueba",
            "Existe cruce de horario.|detalle|asignarDocenteAGrupo",
            "Existe cruce de horario.|detalle|registrarEstudianteEnGrupo",
            "No fue posible registrar el estudiante.|Cupo lleno|registrarEstudianteEnGrupo",
            "El grupo supero su tamaoo moximo.|detalle|registrarEstudianteEnGrupo",
            "El grupo no se encuentra habilitado.|detalle|registrarEstudianteEnGrupo",
            "El usuario se encuentra inactivo.|detalle|asignarDocenteAGrupo",
            "El estudiante se encuentra inactivo.|detalle|asignarDocenteAGrupo",
            "El docente se encuentra inactivo.|detalle|asignarDocenteAGrupo",
            "El usuario ya se encuentra registrado como docente.|detalle|asignarDocenteAGrupo",
            "El primer nombre contiene caracteres no permitidos.|detalle|registrarDocenteDesdeUsuario",
            "El tipo de identificaci?n seleccionado no existe en el sistema.|Validacion en uv_tipo_identificacion|registrarEstudianteEnGrupo",
            "El usuario no existe.|detalle|operacionPrueba",
            "El grupo no existe.|detalle|operacionPrueba",
            "La sesion no existe.|detalle|operacionPrueba",
            "El estudiante no pertenece a la sesion.|detalle|operacionPrueba",
            "El codigo de estado de asistencia no corresponde a una razon de causa registrada.|RazonCausa.codigo = [ABC] no existe.|registrarAsistenciasSesion",
            "La operacion no pudo completarse por una regla nueva.|detalle|operacionPrueba"
    })
    void un_mensaje_sin_dbcode_ya_no_se_clasifica_por_su_texto(
            final String userMessage,
            final String technicalMessage,
            final String operation
    ) {
        final DatabaseOperationException exception = assertThrows(
                DatabaseOperationException.class,
                () -> translateFailure(userMessage, technicalMessage, operation)
        );

        assertEquals("ERR_DB_UNCLASSIFIED", exception.getCode());
        assertEquals(SAFE_INTERNAL_MESSAGE, exception.getMessage());
    }

    @ParameterizedTest
    @CsvSource({
            "ERR_MATRICULA_DUPLICADA, ERR_MATRICULA_DUPLICADA",
            "ERR_CUPO_SUPERADO, ERR_CUPO_SUPERADO",
            "HOR_001, ERR_CRUCE_HORARIO_ESTUDIANTE",
            "HOR_002, ERR_CRUCE_HORARIO_DOCENTE",
            "ERR_UNICIDAD_DOCUMENTO, ERR_UNICIDAD_DOCUMENTO",
            "ERR_GRUPO_NO_HABILITADO, ERR_GRUPO_NO_HABILITADO",
            "USU_002, ERR_USUARIO_INACTIVO",
            "DOC_002, ERR_DOCENTE_YA_REGISTRADO"
    })
    void dbcode_de_conflicto_equivalente_a_los_mensajes_retirados_lanza_conflictException_con_catalogo(
            final String dbCode,
            final String expectedCode
    ) {
        final ConflictException exception = assertThrows(
                ConflictException.class,
                () -> translateFailure("irrelevante", "DBCODE=" + dbCode + "|detalle", OPERATION)
        );

        assertEquals(expectedCode, exception.getCode());
        assertEquals(catalogMessage(expectedCode), exception.getMessage());
    }

    @Test
    void val_006_correo_duplicado_es_conflicto_generico_con_el_texto_de_la_bd() {
        final ConflictException exception = assertThrows(
                ConflictException.class,
                () -> translateFailure("La dirección de correo electrónico ya se encuentra registrada.", "DBCODE=VAL_006|detalle", OPERATION)
        );

        assertEquals("CONFLICT", exception.getCode());
    }

    @Test
    void conflicto_identidad_de_db_se_traduce_a_conflictException_con_codigo_neutral() {
        final ConflictException exception = assertThrows(ConflictException.class, () -> translateFailure(
                "Los datos de identificación suministrados no corresponden de forma unívoca al mismo usuario.",
                "DBCODE=IDN_001|Conflicto de identidad: correo y documento compuesto no resuelven de forma unívoca.",
                "crearDecano"
        ));

        assertEquals("ERR_IDENTIDAD_USUARIO_CONFLICTO", exception.getCode());
        assertEquals(UsuarioErrorCode.ERR_IDENTIDAD_USUARIO_CONFLICTO.defaultMessage(), exception.getMessage());
    }

    @Test
    void clasificacion_de_identidad_no_captura_conflicto_generico() {
        final DatabaseOperationException exception = assertThrows(DatabaseOperationException.class,
                () -> translateFailure("Conflicto de horario nuevo.", "crearDecano"));

        assertEquals("ERR_DB_UNCLASSIFIED", exception.getCode());
    }

    @ParameterizedTest
    @CsvSource({
            "USU_001, ERR_USUARIO_NO_EXISTE",
            "EST_001, ERR_ESTUDIANTE_NO_EXISTE",
            "DOC_001, ERR_DOCENTE_NO_EXISTE",
            "ERR_GRUPO_NO_EXISTE, ERR_GRUPO_NO_EXISTE",
            "SES_001, RESOURCE_NOT_FOUND"
    })
    void dbcode_equivalente_a_los_mensajes_de_inexistencia_retirados_lanza_resourceNotFoundException(
            final String dbCode,
            final String expectedCode
    ) {
        final ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> translateFailure("irrelevante", "DBCODE=" + dbCode + "|detalle", OPERATION)
        );

        assertEquals(expectedCode, exception.getCode());
    }

    @Test
    void dbcode_rc_001_estado_de_asistencia_invalido_lanza_validationException_no_500() {
        final ValidationException exception = assertThrows(
                ValidationException.class,
                () -> translateFailure("irrelevante", "DBCODE=RC_001|RazonCausa.codigo = [ABC] no existe.", "registrarAsistenciasSesion")
        );

        assertEquals("VALIDATION_ERROR", exception.getCode());
    }

    @Test
    void dbcode_est_004_estudiante_fuera_de_grupo_lanza_forbiddenException_no_500() {
        final ForbiddenException exception = assertThrows(
                ForbiddenException.class,
                () -> translateFailure("irrelevante", "DBCODE=EST_004|El estudiante no esta inscrito en el grupo.", "registrarAsistenciasSesion")
        );

        assertEquals("FORBIDDEN", exception.getCode());
    }

    @Test
    void mensaje_desconocido_lanza_databaseOperationException_con_err_db_unclassified() {
        final DatabaseOperationException exception = assertThrows(
                DatabaseOperationException.class,
                () -> translateFailure("La operacion no pudo completarse por una regla nueva.", OPERATION)
        );

        assertEquals("ERR_DB_UNCLASSIFIED", exception.getCode());
        assertEquals(SAFE_INTERNAL_MESSAGE, exception.getMessage());
    }

    @Test
    void mensaje_null_lanza_databaseOperationException_con_err_db_unclassified() {
        final DatabaseOperationException exception = assertThrows(
                DatabaseOperationException.class,
                () -> translateFailure(null, OPERATION)
        );

        assertEquals("ERR_DB_UNCLASSIFIED", exception.getCode());
        assertEquals(SAFE_INTERNAL_MESSAGE, exception.getMessage());
    }

    @Test
    void mensaje_usuario_null_o_vacio_usa_fallback_seguro_sin_mensaje_tecnico() {
        final ConflictException exception = assertThrows(
                ConflictException.class,
                () -> translateFailure(null, "DBCODE=ERR_UNICIDAD_DOCUMENTO|detalle", OPERATION)
        );

        assertEquals("ERR_UNICIDAD_DOCUMENTO", exception.getCode());
        assertEquals(UsuarioErrorCode.ERR_UNICIDAD_DOCUMENTO.defaultMessage(), exception.getMessage());
    }

    @Test
    void mensaje_tecnico_no_se_usa_como_mensaje_publico_de_la_excepcion() {
        final DatabaseOperationException exception = assertThrows(
                DatabaseOperationException.class,
                () -> translateFailure(null, OPERATION)
        );

        assertEquals(SAFE_INTERNAL_MESSAGE, exception.getMessage());
    }

    @Test
    void estado_exitoso_no_lanza_excepcion() {
        assertDoesNotThrow(() -> DbExceptionTranslator.throwIfFailed(
                true,
                USER_MESSAGE,
                TECHNICAL_MESSAGE,
                CORRELATION_ID,
                OPERATION
        ));
    }

    @ParameterizedTest
    @CsvSource({"FAC_001", "DEC_001"})
    void dbcode_de_facultad_o_decano_inexistente_lanza_resource_not_found(final String dbCode) {
        final ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> translateFailure("irrelevante", "DBCODE=" + dbCode + "|detalle", OPERATION)
        );

        assertEquals("RESOURCE_NOT_FOUND", exception.getCode());
    }

    @ParameterizedTest
    @CsvSource({
            "TPR_001, El tipo de programa especificado no existe en el sistema.",
            "ARE_001, El área de conocimiento especificada no existe en el sistema."
    })
    void dbcode_de_tipo_programa_o_area_inexistente_lanza_resource_not_found_con_mensaje_propio(
            final String dbCode, final String mensaje) {
        final ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> translateFailure("irrelevante", "DBCODE=" + dbCode + "|detalle", OPERATION)
        );

        assertEquals(dbCode, exception.getCode());
        assertEquals(mensaje, exception.getMessage());
    }

    @ParameterizedTest
    @CsvSource({
            "TPR_002, Ya existe un tipo de programa con el mismo código o nombre.",
            "ARE_002, Ya existe un área de conocimiento con el mismo código o nombre."
    })
    void dbcode_de_tipo_programa_o_area_duplicado_lanza_conflict_con_mensaje_propio(
            final String dbCode, final String mensaje) {
        final ConflictException exception = assertThrows(
                ConflictException.class,
                () -> translateFailure("irrelevante", "DBCODE=" + dbCode + "|detalle", OPERATION)
        );

        assertEquals(dbCode, exception.getCode());
        assertEquals(mensaje, exception.getMessage());
    }

    @Test
    void dbcode_decano_ya_titular_de_otra_facultad_activa_lanza_conflict() {
        final ConflictException exception = assertThrows(
                ConflictException.class,
                () -> translateFailure("irrelevante", "DBCODE=FAC_002|detalle", OPERATION)
        );

        assertEquals("FAC_002", exception.getCode());
    }

    private void translateFailure(final String userMessage, final String operation) {
        translateFailure(userMessage, TECHNICAL_MESSAGE, operation);
    }

    private void translateFailure(final String userMessage, final String technicalMessage, final String operation) {
        DbExceptionTranslator.throwIfFailed(
                false,
                userMessage,
                technicalMessage,
                CORRELATION_ID,
                operation
        );
    }

    private void assertCatalogMessage(final String expectedCode, final String actualMessage) {
        assertEquals(catalogMessage(expectedCode), actualMessage);
    }

    private String catalogMessage(final String expectedCode) {
        for (final ErrorDefinition errorDefinition : new ErrorDefinition[] {
                GrupoErrorCode.ERR_MATRICULA_DUPLICADA,
                GrupoErrorCode.ERR_CUPO_SUPERADO,
                GrupoErrorCode.ERR_CRUCE_HORARIO_ESTUDIANTE,
                GrupoErrorCode.ERR_CRUCE_HORARIO_DOCENTE,
                GrupoErrorCode.ERR_GRUPO_NO_HABILITADO,
                UsuarioErrorCode.ERR_UNICIDAD_CORREO,
                UsuarioErrorCode.ERR_UNICIDAD_DOCUMENTO,
                UsuarioErrorCode.ERR_USUARIO_INACTIVO,
                EstudianteErrorCode.ERR_ESTUDIANTE_INACTIVO,
                DocenteErrorCode.ERR_DOCENTE_INACTIVO,
                DocenteErrorCode.ERR_DOCENTE_YA_REGISTRADO
        }) {
            if (errorDefinition.code().equals(expectedCode)) {
                return errorDefinition.defaultMessage();
            }
        }
        throw new IllegalArgumentException(expectedCode);
    }
}
