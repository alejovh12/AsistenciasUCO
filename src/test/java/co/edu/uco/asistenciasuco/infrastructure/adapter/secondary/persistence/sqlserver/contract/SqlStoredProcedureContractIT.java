package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.contract;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Certifica que cada stored procedure publico consumido por el backend coincide, parametro a
 * parametro, con el contrato real vigente en {@code gestionasistenciadb}. Cada procedimiento se
 * valida como un caso independiente (via {@link ParameterizedTest}) para que un mismatch en uno
 * no oculte el resultado de los demas.
 */
@Tag("integration")
@SpringBootTest
@MockitoBean(types = JwtDecoder.class)
class SqlStoredProcedureContractIT {

    private static final String SQL_PARAMETROS_POR_PROCEDIMIENTO = """
            SELECT
                p.name AS parameterName,
                TYPE_NAME(p.user_type_id) AS typeName,
                p.is_output AS output
            FROM sys.objects o
            INNER JOIN sys.parameters p ON p.object_id = o.object_id
            WHERE SCHEMA_NAME(o.schema_id) = 'dbo'
              AND o.type = 'P'
              AND o.name = ?
            ORDER BY p.parameter_id
            """;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @ParameterizedTest(name = "{0}")
    @MethodSource("contratosEsperados")
    void stored_procedure_publico_coincide_con_el_contrato_real_de_la_db(
            final String procedureName,
            final List<SqlParameterContract> expectedParameters
    ) {
        final List<SqlParameterContract> actualParameters = jdbcTemplate.query(
                SQL_PARAMETROS_POR_PROCEDIMIENTO,
                (resultSet, rowNum) -> new SqlParameterContract(
                        resultSet.getString("parameterName"),
                        resultSet.getString("typeName"),
                        resultSet.getBoolean("output")
                ),
                procedureName
        );

        assertTrue(
                !actualParameters.isEmpty(),
                () -> "Contrato SQL incompatible:\n" + procedureName + "\nesperaba procedimiento almacenado existente"
        );

        for (final SqlParameterContract expectedParameter : expectedParameters) {
            if (!actualParameters.contains(expectedParameter)) {
                fail("Contrato SQL incompatible:\n"
                        + procedureName
                        + "\nesperaba parametro "
                        + expectedParameter.parameterName()
                        + "\nparametros reales: " + actualParameters);
            }
        }

        assertEquals(
                expectedParameters,
                actualParameters,
                () -> "Contrato SQL incompatible:\n" + procedureName + "\nparametros actuales no coinciden con el backend"
        );
    }

    /**
     * D9 (addendum ATA I.1): {@code usp_abrir_toma_asistencia} conserva sus ocho columnas y agrega al final las de la toma
     * que cerro sola; el adaptador las lee por posicion (11 columnas).
     */
    @Test
    void abrir_toma_expone_en_orden_las_ocho_columnas_vigentes_y_las_tres_de_la_toma_cerrada_anterior() {
        final List<String> columnas = jdbcTemplate.queryForList(
                "SELECT name FROM sys.dm_exec_describe_first_result_set_for_object(OBJECT_ID('dbo.usp_abrir_toma_asistencia'), NULL) "
                        + "ORDER BY column_ordinal",
                String.class);

        assertEquals(List.of("idCorrelacion", "mensajeUsuarioResultado", "mensajeTecnicoResultado", "estadoResultado", "idToma",
                "numero", "codigoModo", "usaCodigoQr", "fechaAperturaUtc", "ventanaCierreUtc", "totalTomasSesion", "horasToma",
                "idTomaCerradaAnterior", "numeroTomaCerradaAnterior", "totalAusentesMarcadosAnterior"), columnas);
    }

    /**
     * DEC-081: {@code usp_crear_receso_academico} devuelve primero la tupla canonica con tres columnas extra y, con
     * {@code @incluirDetalle = 1}, un segundo conjunto con las sesiones canceladas; el adaptador las lee por posicion.
     */
    @Test
    void crear_receso_expone_las_siete_columnas_de_la_tupla_con_el_conteo_de_sesiones() {
        final List<String> columnas = jdbcTemplate.queryForList(
                "SELECT name FROM sys.dm_exec_describe_first_result_set_for_object(OBJECT_ID('dbo.usp_crear_receso_academico'), NULL) "
                        + "ORDER BY column_ordinal",
                String.class);

        assertEquals(List.of("idCorrelacion", "mensajeUsuarioResultado", "mensajeTecnicoResultado", "estadoResultado", "idReceso",
                "sesionesCanceladas", "sesionesConAsistencia"), columnas);
    }

    /** DEC-081: {@code usp_previsualizar_horario_grupo} agrega {@code entero19} y {@code entero20} al final (36 columnas). */
    @Test
    void previsualizar_horario_agrega_los_conteos_de_receso_al_final_de_las_treinta_y_cuatro_columnas_previas() {
        final List<String> columnas = jdbcTemplate.queryForList(
                "SELECT name FROM sys.dm_exec_describe_first_result_set_for_object(OBJECT_ID('dbo.usp_previsualizar_horario_grupo'), NULL) "
                        + "ORDER BY column_ordinal",
                String.class);

        assertEquals(36, columnas.size());
        assertEquals(List.of("bandera1", "bandera2", "entero19", "entero20"), columnas.subList(32, 36));
    }

    /**
     * {@code sys.parameters.has_default_value} NO distingue de forma confiable "sin default" de
     * "default = NULL" (limitacion documentada de metadata de SQL Server: el propio
     * {@code default_value} queda NULL en ambos casos). Por eso la nulabilidad de
     * {@code @idUsuarioEjecutor} se verifica contra el texto fuente real via
     * {@code OBJECT_DEFINITION}, no contra {@code sys.parameters}.
     */
    @Test
    void idUsuarioEjecutor_de_registrar_asistencias_sesion_permite_null_segun_texto_fuente_real() {
        final String definition = jdbcTemplate.queryForObject(
                "SELECT OBJECT_DEFINITION(OBJECT_ID('dbo.usp_registrar_asistencias_sesion'))",
                String.class
        );

        assertTrue(definition != null && definition.replaceAll("\\s+", " ")
                        .contains("@idUsuarioEjecutor UNIQUEIDENTIFIER = NULL"),
                () -> "El contrato fuente de usp_registrar_asistencias_sesion cambio: "
                        + "@idUsuarioEjecutor ya no declara '= NULL' como valor por defecto.");
    }

    /**
     * Inventario completo de los 19 stored procedures publicos realmente invocados por los
     * adapters SQL Server del backend (ver auditoria de esta microfase). Cada entrada refleja el
     * contrato vigente en la DB real, incluyendo los procedimientos donde {@code @idUsuarioEjecutor}
     * fue agregado y, en {@code usp_crear_decano} y {@code usp_crear_coordinador}, donde CULM-001 D.5 agrego
     * {@code @idTipoIdIdentificacion} al final (CONTRACT D v2 §6.3, OBS-10).
     */
    private static Stream<Arguments> contratosEsperados() {
        return Stream.of(
                // VAL ROL-05 (2026-11-12): usp_sincronizar_usuario se retiro con POST /api/v1/usuarios (migracion BD 39).
                Arguments.of("usp_crear_decano", List.of(
                        input("@idDecano", "uniqueidentifier"),
                        input("@numeroIdentificacion", "nvarchar"),
                        input("@primerNombre", "nvarchar"),
                        input("@segundoNombre", "nvarchar"),
                        input("@primerApellido", "nvarchar"),
                        input("@segundoApellido", "nvarchar"),
                        input("@correo", "nvarchar"),
                        input("@idFacultad", "uniqueidentifier"),
                        input("@nombreFacultad", "nvarchar"),
                        input("@password", "nvarchar"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idTipoIdIdentificacion", "uniqueidentifier") // CULM-001 D.5 (CONTRACT D v2 §6.3, OBS-10)
                )),
                Arguments.of("usp_crear_coordinador", List.of(
                        input("@idCoordinador", "uniqueidentifier"),
                        input("@numeroIdentificacion", "nvarchar"),
                        input("@primerNombre", "nvarchar"),
                        input("@segundoNombre", "nvarchar"),
                        input("@primerApellido", "nvarchar"),
                        input("@segundoApellido", "nvarchar"),
                        input("@correo", "nvarchar"),
                        input("@idPrograma", "uniqueidentifier"),
                        input("@idFacultad", "uniqueidentifier"),
                        input("@password", "nvarchar"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idTipoIdIdentificacion", "uniqueidentifier") // CULM-001 D.5 (CONTRACT D v2 §6.3, OBS-10)
                )),
                // DEC-065 (5): altas compuestas (persona + rol + facultad / programa en una sola transaccion de BD).
                Arguments.of("usp_crear_decano_con_facultad", List.of(
                        input("@idDecano", "uniqueidentifier"),
                        input("@numeroIdentificacion", "nvarchar"),
                        input("@primerNombre", "nvarchar"),
                        input("@segundoNombre", "nvarchar"),
                        input("@primerApellido", "nvarchar"),
                        input("@segundoApellido", "nvarchar"),
                        input("@correo", "nvarchar"),
                        input("@password", "nvarchar"),
                        input("@nombreFacultad", "nvarchar"),
                        input("@codigoFacultad", "nvarchar"),
                        input("@idInstitucion", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idTipoIdIdentificacion", "uniqueidentifier")
                )),
                Arguments.of("usp_crear_coordinador_con_programa", List.of(
                        input("@idCoordinador", "uniqueidentifier"),
                        input("@numeroIdentificacion", "nvarchar"),
                        input("@primerNombre", "nvarchar"),
                        input("@segundoNombre", "nvarchar"),
                        input("@primerApellido", "nvarchar"),
                        input("@segundoApellido", "nvarchar"),
                        input("@correo", "nvarchar"),
                        input("@password", "nvarchar"),
                        input("@nombrePrograma", "nvarchar"),
                        input("@idTipoPrograma", "uniqueidentifier"),
                        input("@idModalidad", "uniqueidentifier"),
                        input("@idJornada", "uniqueidentifier"),
                        input("@idFacultad", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idTipoIdIdentificacion", "uniqueidentifier")
                )),
                Arguments.of("usp_crear_asignatura", List.of(
                        input("@idAsignatura", "uniqueidentifier"),
                        input("@codigo", "nvarchar"),
                        input("@nombre", "nvarchar"),
                        input("@creditos", "int"),
                        input("@idPlanEstudio", "uniqueidentifier"),
                        input("@semestreNumero", "int"),
                        input("@nombreArea", "nvarchar"),
                        input("@nombreComponente", "nvarchar"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@codigoCaracter", "nvarchar"),   // CULM-001 B2NM (DEC-019, CONTRACT B2 2.7.2)
                        input("@horasSemanales", "int")   // SES-GEN-01 (migracion 64 de BD): horas semanales de la materia, NULL = sin cargar
                )),
                Arguments.of("usp_actualizar_asignatura", List.of(
                        input("@idAsignatura", "uniqueidentifier"),
                        input("@codigo", "nvarchar"),
                        input("@nombre", "nvarchar"),
                        input("@creditos", "int"),
                        input("@idPlanEstudio", "uniqueidentifier"),
                        input("@semestreNumero", "int"),
                        input("@nombreArea", "nvarchar"),
                        input("@nombreComponente", "nvarchar"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@codigoCaracter", "nvarchar"),   // CULM-001 B2NM (DEC-019, CONTRACT B2 2.7.2)
                        input("@horasSemanales", "int")   // SES-GEN-01 (migracion 64 de BD): horas semanales de la materia, NULL = sin cargar
                )),
                Arguments.of("usp_toggle_estado_asignatura", List.of(
                        input("@idAsignatura", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@estaActivaDeseada", "bit")   // HU074: NULL = alternar
                )),
                Arguments.of("usp_alternar_estado_plan_estudio", List.of(   // E2E V2B-011 (migracion 113)
                        input("@idPlanEstudio", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_registrar_o_actualizar_plan_estudio", List.of(
                        input("@idPlanEstudio", "uniqueidentifier"),
                        input("@idPrograma", "uniqueidentifier"),
                        input("@inp", "int"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_ejecutar_cierre_masivo_periodo", List.of(
                        input("@codigoPeriodo", "nvarchar"),
                        input("@idActor", "nvarchar"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_crear_grupo", List.of(
                        input("@idGrupo", "uniqueidentifier"),
                        input("@idAsignatura", "uniqueidentifier"),
                        input("@idPeriodoAcademico", "uniqueidentifier"),
                        input("@codigo", "int"),
                        input("@nombre", "nvarchar"),
                        input("@idDocente", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        // DEC-077 (migracion 61 de BD): parametro aditivo con DEFAULT NULL; el Backend no lo envia (la BD toma el
                        // programa de la asignatura que coordina el ejecutor).
                        input("@idProgramaResponsable", "uniqueidentifier")
                )),
                Arguments.of("usp_actualizar_grupo", List.of(
                        input("@idGrupo", "uniqueidentifier"),
                        input("@codigo", "int"),
                        input("@nombre", "nvarchar"),
                        input("@idDocente", "uniqueidentifier"),
                        input("@cupoMaximo", "int"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_generar_sesiones_grupo", List.of(
                        input("@idGrupo", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_registrar_estudiante_en_grupo", List.of(
                        input("@idGrupo", "uniqueidentifier"),
                        input("@numeroIdentificacion", "nvarchar"),
                        input("@primerNombre", "nvarchar"),
                        input("@segundoNombre", "nvarchar"),
                        input("@primerApellido", "nvarchar"),
                        input("@segundoApellido", "nvarchar"),
                        input("@correo", "nvarchar"),
                        input("@password", "nvarchar"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idTipoIdIdentificacion", "uniqueidentifier"),
                        input("@idPrograma", "uniqueidentifier")   // CULM-001 B2NM (DEC-020, S3): programa elegido en grupos con varios programas
                )),
                Arguments.of("usp_crear_sesion", List.of(
                        input("@idGrupo", "uniqueidentifier"),
                        input("@nombre", "nvarchar"),
                        input("@fechaHoraInicio", "datetime2"),
                        input("@fechaHoraFin", "datetime2"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_actualizar_sesion", List.of(
                        input("@idSesion", "uniqueidentifier"),
                        input("@nombre", "nvarchar"),
                        input("@fechaHoraInicio", "datetime2"),
                        input("@fechaHoraFin", "datetime2"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_cerrar_sesion", List.of(
                        input("@idSesion", "uniqueidentifier"),
                        input("@idDocente", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_registrar_asistencias_sesion", List.of(
                        input("@idSesion", "uniqueidentifier"),
                        input("@asistenciaJSON", "nvarchar"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_radicar_solicitud_revision_asistencia", List.of(
                        input("@idEstudiante", "uniqueidentifier"),
                        input("@idSesion", "uniqueidentifier"),
                        input("@categoria", "nvarchar"),
                        input("@justificacion", "nvarchar"),
                        input("@soporteNombre", "nvarchar"),
                        input("@soporteUrl", "nvarchar"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_resolver_solicitud_revision_asistencia", List.of(
                        input("@idSolicitud", "uniqueidentifier"),
                        input("@idDocente", "uniqueidentifier"),
                        input("@accion", "nvarchar"),
                        input("@respuestaDocente", "nvarchar"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        // PC (puntos de control, migracion BD 37): opcional al final, NULL = EX.
                        input("@codigoResultadoAprobacion", "nvarchar")
                )),
                // LB-004D (ONE_TABLE): soporte de revision. La v1 de arriba permanece intacta.
                Arguments.of("usp_registrar_archivo_soporte", List.of(
                        input("@idArchivoSoporte", "uniqueidentifier"),
                        input("@nombreOriginal", "nvarchar"),
                        input("@tipoContenido", "varchar"),
                        input("@tamanioBytes", "bigint"),
                        input("@checksumSha256", "char"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_radicar_solicitud_revision_asistencia_v2", List.of(
                        input("@idEstudiante", "uniqueidentifier"),
                        input("@idSesion", "uniqueidentifier"),
                        input("@categoria", "nvarchar"),
                        input("@justificacion", "nvarchar"),
                        input("@idArchivoSoporte", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                // CULM-001 D.2 (HU014/HU015): radicacion con categoria y varios soportes (arreglo JSON de GUID) y configuracion de reclamos.
                Arguments.of("usp_radicar_solicitud_revision_asistencia_v3", List.of(
                        input("@idEstudiante", "uniqueidentifier"),
                        input("@idSesion", "uniqueidentifier"),
                        input("@categoria", "nvarchar"),
                        input("@justificacion", "nvarchar"),
                        input("@idsArchivoSoporte", "nvarchar"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_configuracion_reclamos", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_archivo_soporte_autorizado", List.of(
                        input("@idArchivoSoporte", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                // DEUDA-001 P3 (TD-CULM001-D-04): depuracion de soportes en borrador (SP de sistema, sin ejecutor).
                Arguments.of("usp_consultar_soportes_borrador_vencidos", List.of(
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@fechaReferenciaUtc", "datetime2"),
                        input("@maximoRegistros", "int")
                )),
                Arguments.of("usp_marcar_soporte_huerfano", List.of(
                        input("@idArchivoSoporte", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@fechaReferenciaUtc", "datetime2")
                )),
                // DEUDA-002 C (TD-130): reintento por BD del borrado del objeto de soportes huerfanos (SP de sistema, sin ejecutor).
                Arguments.of("usp_consultar_soportes_huerfanos_pendientes_borrado", List.of(
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@maximoRegistros", "int")
                )),
                Arguments.of("usp_marcar_objeto_soporte_borrado", List.of(
                        input("@idArchivoSoporte", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier")
                )),

                // CIERRE-W1A: busqueda y filtro por grupo en servidor (parametros opcionales al final).
                Arguments.of("usp_consultar_solicitudes_revision_docente", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@codigoEstado", "nvarchar"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int"),
                        input("@busqueda", "nvarchar"),
                        input("@idGrupo", "uniqueidentifier")
                )),
                // CULM-001 C.1: alertas de inasistencia, revision de cancelacion y audiencias del SSE.
                Arguments.of("usp_evaluar_alertas_inasistencia_grupo", List.of(
                        input("@idGrupo", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idEstudianteGrupo", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_grupos_pendientes_evaluacion_alertas", List.of(
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@tamanoLote", "int"),
                        input("@idPeriodoAcademico", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_alertas_estudiante", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int"),
                        input("@soloNoLeidas", "bit"),
                        input("@soloVigentes", "bit"),
                        input("@idGrupo", "uniqueidentifier")
                )),
                Arguments.of("usp_decidir_revision_cancelacion", List.of(
                        input("@idRevision", "uniqueidentifier"),
                        input("@codigoDecision", "nvarchar"),
                        input("@motivo", "nvarchar"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_resolver_revision_cancelacion", List.of(
                        input("@idRevision", "uniqueidentifier"),
                        input("@codigoDecision", "nvarchar"),
                        input("@motivo", "nvarchar"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_revisiones_cancelacion_coordinador_paginado", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int"),
                        input("@soloPendientes", "bit"),
                        input("@codigoEstado", "nvarchar"),
                        input("@idPrograma", "uniqueidentifier"),
                        input("@idGrupo", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_revisiones_cancelacion_decano_paginado", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int"),
                        input("@soloPendientes", "bit"),
                        input("@codigoEstado", "nvarchar"),
                        input("@idPrograma", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_revisiones_cancelacion_docente_paginado", List.of(
                        input("@idUsuario", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@soloPendientes", "bit"),
                        input("@idGrupo", "uniqueidentifier"),
                        input("@estado", "nvarchar"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int")
                )),
                Arguments.of("usp_consultar_destinatarios_revision_cancelacion", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idRevision", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_audiencias_realtime_grupo", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idGrupo", "uniqueidentifier")
                )),
                Arguments.of("usp_actualizar_resolutores_revisiones_cancelacion", List.of(
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@tamanoLote", "int")
                )),
                // CULM-001 B.1: cancelacion de sesion (HU047), festivos y generacion v2 que invoca el backend.
                Arguments.of("usp_cancelar_sesion", List.of(
                        input("@idSesion", "uniqueidentifier"),
                        input("@motivo", "nvarchar"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_destinatarios_sesion_cancelada", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idSesion", "uniqueidentifier"),
                        input("@estaCancelada", "bit")
                )),
                // CULM-001 / DEC-064: sesiones manuales (aviso, cancelacion por el coordinador y catalogo de motivos).
                Arguments.of("usp_cancelar_sesion_coordinador", List.of(
                        input("@idSesion", "uniqueidentifier"),
                        input("@codigoMotivo", "nvarchar"),
                        input("@observacion", "nvarchar"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_destinatarios_sesion_manual", List.of(
                        input("@idSesion", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_motivos_cancelacion_sesion", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                // DEC-065 (2): solicitud de sesion extraordinaria con aval del coordinador.
                Arguments.of("usp_aprobar_solicitud_sesion", List.of(
                        input("@idSesion", "uniqueidentifier"),
                        input("@observacion", "nvarchar"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_rechazar_solicitud_sesion", List.of(
                        input("@idSesion", "uniqueidentifier"),
                        input("@codigoMotivo", "nvarchar"),
                        input("@observacion", "nvarchar"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_solicitudes_sesion_coordinador_paginado", List.of(
                        input("@idUsuario", "uniqueidentifier"),
                        input("@soloPendientes", "bit"),
                        input("@idPrograma", "uniqueidentifier"),
                        input("@idGrupo", "uniqueidentifier"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int"),
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_solicitudes_sesion_docente_paginado", List.of(
                        input("@idUsuario", "uniqueidentifier"),
                        input("@soloPendientes", "bit"),
                        input("@idGrupo", "uniqueidentifier"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int"),
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_sesiones_calendario_estudiante", List.of(
                        input("@idUsuario", "uniqueidentifier"),
                        input("@desde", "date"),
                        input("@hasta", "date"),
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_sesiones_calendario_docente", List.of(
                        input("@idUsuario", "uniqueidentifier"),
                        input("@desde", "date"),
                        input("@hasta", "date"),
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_faltas_reclamables_estudiante", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int")
                )),
                Arguments.of("usp_consultar_destinatarios_solicitud_sesion", List.of(
                        input("@idSesion", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_cargar_dias_festivos", List.of(
                        input("@anio", "int"),
                        input("@festivosJSON", "nvarchar"),
                        input("@fuente", "nvarchar"),
                        input("@diferenciasCalculoLocal", "int"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_cargar_dias_festivos_automatico", List.of(
                        input("@anio", "int"),
                        input("@festivosJSON", "nvarchar"),
                        input("@fuente", "nvarchar"),
                        input("@diferenciasCalculoLocal", "int"),
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                Arguments.of("usp_aplicar_festivos_periodo", List.of(
                        input("@idPeriodoAcademico", "uniqueidentifier"),
                        input("@anio", "int"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_aplicar_festivos_automatico", List.of(
                        input("@anio", "int"),
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                Arguments.of("usp_recalcular_sesiones_futuras_zona", List.of(
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_grupos_docente_paginado", List.of(
                        input("@idUsuario", "uniqueidentifier"),
                        input("@busqueda", "nvarchar"),
                        input("@idTipoPrograma", "uniqueidentifier"),
                        input("@idGrupo", "uniqueidentifier"),
                        input("@soloPeriodoVigente", "bit"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int"),
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_materias_estudiante_paginado", List.of(
                        input("@idUsuario", "uniqueidentifier"),
                        input("@busqueda", "nvarchar"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int"),
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_facultades_resumen_paginado", List.of(
                        input("@idUsuario", "uniqueidentifier"),
                        input("@busqueda", "nvarchar"),
                        input("@estaActiva", "bit"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int"),
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_decanos_paginado", List.of(
                        input("@idUsuario", "uniqueidentifier"),
                        input("@busqueda", "nvarchar"),
                        input("@estaActivo", "bit"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int"),
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_areas_paginado", List.of(
                        input("@idUsuario", "uniqueidentifier"),
                        input("@busqueda", "nvarchar"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int"),
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_periodos_academicos_consulta_paginado", List.of(
                        input("@idUsuario", "uniqueidentifier"),
                        input("@busqueda", "nvarchar"),
                        input("@estado", "varchar"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int"),
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_historial_cierres_masivos_paginado", List.of(
                        input("@idUsuario", "uniqueidentifier"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int"),
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                // PAG-SERVIDOR lote 6 (migracion BD 111)
                Arguments.of("usp_consultar_asistencias_toma_filtrada_paginado", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idToma", "uniqueidentifier"),
                        input("@filtroEstado", "varchar"),
                        input("@busqueda", "nvarchar"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int")
                )),
                Arguments.of("usp_marcar_asistencias_toma_masivo", List.of(
                        input("@idToma", "uniqueidentifier"),
                        input("@accion", "varchar"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_resumen_tomas_sesion_paginado", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idSesion", "uniqueidentifier"),
                        input("@busqueda", "nvarchar"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int")
                )),
                Arguments.of("usp_consultar_registros_sesion_paginado", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idSesion", "uniqueidentifier"),
                        input("@busqueda", "nvarchar"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int")
                )),
                Arguments.of("usp_consultar_carga_festivos_anio", List.of(
                        input("@anio", "int"),
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_dias_festivos", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@anio", "int"),
                        input("@incluirInactivos", "bit"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int")
                )),
                Arguments.of("usp_consultar_sesiones_festivo_con_asistencia_paginado", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@anio", "int"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int")
                )),
                Arguments.of("usp_generar_sesiones_grupo_v2", List.of(
                        input("@idGrupo", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                // CULM-001 B.2 (CONTRACT 2.8, 3.11): tomas, QR de asistencia y resumenes por horas.
                Arguments.of("usp_abrir_toma_asistencia", List.of(
                        input("@idSesion", "uniqueidentifier"),
                        input("@codigoModo", "nvarchar"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_cerrar_toma_asistencia", List.of(
                        input("@idToma", "uniqueidentifier"),
                        input("@marcarAusentes", "bit"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_cerrar_tomas_vencidas", List.of(
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                // ATA D1 (HU175): aviso de falta por sesion (comandos de sistema del job)
                Arguments.of("usp_consultar_sesiones_pendientes_aviso_falta", List.of(
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@tamanoLote", "int")
                )),
                Arguments.of("usp_consultar_faltas_sesion_aviso", List.of(
                        input("@idSesion", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                Arguments.of("usp_registrar_aviso_falta_sesion", List.of(
                        input("@idSesion", "uniqueidentifier"),
                        input("@totalEstudiantesAvisados", "int"),
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                // NOTOMA-001: aviso a la coordinacion de la sesion sin toma (comandos de sistema del job)
                Arguments.of("usp_consultar_sesiones_pendientes_aviso_sin_toma", List.of(
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@tamanoLote", "int")
                )),
                Arguments.of("usp_consultar_destinatarios_aviso_sin_toma", List.of(
                        input("@idSesion", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                Arguments.of("usp_registrar_aviso_sesion_sin_toma", List.of(
                        input("@idSesion", "uniqueidentifier"),
                        input("@totalCoordinadoresAvisados", "int"),
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                Arguments.of("usp_registrar_asistencias_toma", List.of(
                        input("@idToma", "uniqueidentifier"),
                        input("@asistenciaJSON", "nvarchar"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_abrir_qr_toma", List.of(
                        input("@idToma", "uniqueidentifier"),
                        input("@tokenHash", "varbinary"),
                        input("@pin", "nchar"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_rotar_token_asistencia_toma", List.of(
                        input("@idToma", "uniqueidentifier"),
                        input("@tokenHash", "varbinary"),
                        input("@pin", "nchar"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_rotar_token_asistencia_automatico", List.of(
                        input("@idToma", "uniqueidentifier"),
                        input("@tokenHash", "varbinary"),
                        input("@pin", "nchar"),
                        input("@forzar", "bit"),
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_tomas_qr_por_rotar", List.of(
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                Arguments.of("usp_cerrar_qr_toma", List.of(
                        input("@idToma", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_registrar_asistencia_por_token", List.of(
                        input("@tokenHash", "varbinary"),
                        input("@pin", "nchar"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_tomas_sesion", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idSesion", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_faltantes_toma_paginado", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idToma", "uniqueidentifier"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int")
                )),
                Arguments.of("usp_consultar_asistencias_toma_paginado", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idToma", "uniqueidentifier"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int")
                )),
                Arguments.of("usp_consultar_resumen_asistencia_grupo_docente_paginado", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idGrupo", "uniqueidentifier"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int"),
                        input("@busqueda", "nvarchar")
                )),
                // CIERRE-W3M: matriz de asistencia del grupo (estudiantes x sesiones) y resumen de sesiones del docente
                Arguments.of("usp_consultar_matriz_asistencia_grupo_docente_paginado", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idGrupo", "uniqueidentifier"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int"),
                        input("@busqueda", "nvarchar")
                )),
                Arguments.of("usp_consultar_resumen_sesiones_grupo_docente", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idGrupo", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_resumen_grupos_docente", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                Arguments.of("usp_actualizar_parametro", List.of(
                        input("@idParametro", "uniqueidentifier"),
                        input("@valor", "nvarchar"),
                        input("@fechaModificacionEsperada", "datetime"),
                        input("@motivo", "nvarchar"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_parametros_paginado", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int"),
                        input("@grupo", "varchar"),
                        input("@texto", "nvarchar"),
                        input("@soloEditables", "bit")
                )),
                Arguments.of("usp_consultar_cambios_parametro_paginado", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idParametro", "uniqueidentifier"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int")
                )),
                Arguments.of("usp_consultar_auditoria_eventos_paginado", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int"),
                        input("@desdeUtc", "datetimeoffset"),
                        input("@hastaUtc", "datetimeoffset"),
                        input("@accion", "varchar"),
                        input("@tipoRecurso", "varchar"),
                        input("@idRecurso", "nvarchar"),
                        input("@idUsuarioActor", "uniqueidentifier"),
                        input("@resultado", "varchar"),
                        input("@soloAsistencia", "bit"),
                        input("@idCorrelacionEvento", "uniqueidentifier"),
                        input("@soloAdministracion", "bit")
                )),
                Arguments.of("usp_consultar_resumen_asistencia_estudiante", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                // CULM-001 D.4 (HU156, CONTRACT §5.2)
                Arguments.of("usp_admitir_estudiante", List.of(
                        input("@idTipoIdIdentificacion", "uniqueidentifier"),
                        input("@numeroIdentificacion", "nvarchar"),
                        input("@primerNombre", "nvarchar"),
                        input("@segundoNombre", "nvarchar"),
                        input("@primerApellido", "nvarchar"),
                        input("@segundoApellido", "nvarchar"),
                        input("@correo", "nvarchar"),
                        input("@password", "nvarchar"),
                        input("@idPrograma", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_programas_institucion_paginado", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int"),
                        input("@texto", "nvarchar"),
                        input("@idFacultad", "uniqueidentifier")
                )),
                // CULM-001 D.1 (HU026B, CONTRACT §2.2): sesiones de la materia del estudiante con la fecha limite de excusa.
                Arguments.of("usp_consultar_sesiones_materia_estudiante", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idMateria", "uniqueidentifier"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int"),
                        // CIERRE-W2B: grupo opcional (NULL = todos los grupos inscritos de la asignatura).
                        input("@idGrupo", "uniqueidentifier")
                )),
                // CIERRE-W2B: indicadores del tablero del estudiante calculados en la base con las mismas materias del listado.
                Arguments.of("usp_consultar_resumen_materias_estudiante", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                // CIERRE-W1B: directorios de personas con ambito por rol y paginacion en servidor.
                Arguments.of("usp_consultar_coordinadores_facultad_paginado", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int"),
                        input("@busqueda", "nvarchar"),
                        input("@estaActivo", "bit"),
                        input("@sinPrograma", "bit")
                )),
                Arguments.of("usp_consultar_docentes_facultad_paginado", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int"),
                        input("@idPrograma", "uniqueidentifier"),
                        input("@busqueda", "nvarchar"),
                        input("@estaActivo", "bit"),
                        input("@idFacultad", "uniqueidentifier"),
                        input("@estadoVinculo", "varchar")
                )),
                Arguments.of("usp_buscar_estudiantes_institucion_paginado", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int"),
                        input("@busqueda", "nvarchar"),
                        input("@idFacultad", "uniqueidentifier"),
                        input("@estaActivo", "bit")
                )),
                // Migracion 63: semestre actual del estudiante en el programa (coordinador).
                Arguments.of("usp_actualizar_semestre_estudiante_programa", List.of(
                        input("@idEstudiante", "uniqueidentifier"),
                        input("@idPrograma", "uniqueidentifier"),
                        input("@semestreActual", "int"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                // CIERRE-W2A: filtro por caracter en servidor (parametro opcional al final) y opciones del consolidado con ambito.
                Arguments.of("usp_consultar_asignaturas_coordinador_paginado", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int"),
                        input("@idPrograma", "uniqueidentifier"),
                        input("@busqueda", "nvarchar"),
                        input("@estaActiva", "bit"),
                        input("@codigoCaracter", "nvarchar")
                )),
                Arguments.of("usp_consultar_asignaturas_ambito_consolidado", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idPeriodoAcademico", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_docentes_ambito_consolidado", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idPeriodoAcademico", "uniqueidentifier")
                )),
                // DEC-081 (migracion 68): receso academico del periodo (crear con dos conjuntos de resultados, retirar, consultar y avisar).
                Arguments.of("usp_crear_receso_academico", List.of(
                        input("@idPeriodo", "uniqueidentifier"),
                        input("@fecha", "date"),
                        input("@motivo", "nvarchar"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idReceso", "uniqueidentifier"),
                        input("@incluirDetalle", "bit")
                )),
                Arguments.of("usp_retirar_receso_academico", List.of(
                        input("@idReceso", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_recesos_periodo", List.of(
                        input("@idPeriodo", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idUsuarioEjecutor", "uniqueidentifier")
                )),
                Arguments.of("usp_consultar_destinatarios_receso_academico", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idReceso", "uniqueidentifier")
                )),
                // E2E P3 F-09: destinatarios del aviso de las sesiones que cancelo la recarga de festivos
                Arguments.of("usp_consultar_destinatarios_festivos_aplicados", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                // E2E P3 Ola 1 F5: indicadores de facultades del administrador
                Arguments.of("usp_consultar_indicadores_facultades", List.of(
                        input("@idUsuario", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier")
                )),
                // E2E P3 V2B-229: @busqueda se agrega al final del directorio de estudiantes
                Arguments.of("usp_consultar_directorio_estudiantes_paginado", List.of(
                        input("@idUsuarioEjecutor", "uniqueidentifier"),
                        input("@idCorrelacion", "uniqueidentifier"),
                        input("@idEstudiante", "uniqueidentifier"),
                        input("@idTipoIdentificacion", "uniqueidentifier"),
                        input("@numeroIdentificacion", "nvarchar"),
                        input("@nombre", "nvarchar"),
                        input("@correo", "nvarchar"),
                        input("@idInstitucion", "uniqueidentifier"),
                        input("@idFacultad", "uniqueidentifier"),
                        input("@idPrograma", "uniqueidentifier"),
                        input("@idGrupo", "uniqueidentifier"),
                        input("@activo", "bit"),
                        input("@numeroPagina", "int"),
                        input("@tamanoPagina", "int"),
                        input("@busqueda", "nvarchar")
                ))
        );
    }

    private static SqlParameterContract input(final String parameterName, final String typeName) {
        return new SqlParameterContract(parameterName, typeName, false);
    }

    private record SqlParameterContract(String parameterName, String typeName, boolean output) {
    }
}
