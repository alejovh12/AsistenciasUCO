package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository;

import co.edu.uco.asistenciasuco.application.features.asistencia.common.PaginaResultado;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.AsistenciaTomaFila;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.AsistenciaTomaFiltradaFila;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.AsistenciasTomaFiltradas;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.ConteosToma;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.FaltanteTomaFila;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.RegistroSesionFila;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.ResumenTomasSesionFila;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.ResumenTomasSesionPaginadaFila;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.TomaAsistenciaResumen;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.TomasSesionResumen;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.TomaAsistenciaRepositoryPort;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.entity.UvTomaAsistenciaEntity;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.procedure.JpaProcedureExecutor;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.procedure.ProcedureRow;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.query.JpaQueryExecutor;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.query.NativeRowValues;
import co.edu.uco.asistenciasuco.infrastructure.observability.correlation.CorrelationIdContext;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * CULM-001 B.2 (DEC-013): tomas de asistencia via procedimientos almacenados (JPA, {@code EXEC} nativo). Los comandos
 * validan la cardinalidad exacta de la fila canonica mas sus columnas adicionales; las consultas leen cada columna por su
 * NOMBRE ({@link Tuple}), de modo que una columna nueva al final del SP no rompe el mapeo. El ambito (RBAC DOCENTE y
 * titularidad) lo fuerza cada SP; un rechazo de consulta llega como {@code THROW} con {@code DBCODE} y se traduce con
 * {@link DbCodeTranslator}.
 */
@Repository
public class TomaAsistenciaJpaRepository implements TomaAsistenciaRepositoryPort {
    private static final String PARAM_NOMBRE_COMPLETO_ESTUDIANTE = "nombreCompletoEstudiante";

    private static final ObjectMapper JSON = JsonMapper.builder().build();
    private static final String P_CORRELACION = "idCorrelacion";
    private static final String P_USUARIO = "idUsuarioEjecutor";
    private static final String P_TOMA = "idToma";
    private static final String P_SESION = "idSesion";
    private static final String C_GRUPO = "idGrupo";
    private static final String C_ESTUDIANTE = "idEstudiante";
    private static final String C_TOTAL = "totalRegistros";
    private static final String P_BUSQUEDA = "busqueda";

    static final String SQL_ABRIR = """
            EXEC dbo.usp_abrir_toma_asistencia
                 @idSesion = :idSesion, @codigoModo = :codigoModo,
                 @idCorrelacion = :idCorrelacion, @idUsuarioEjecutor = :idUsuarioEjecutor
            """;
    static final String SQL_CERRAR = """
            EXEC dbo.usp_cerrar_toma_asistencia
                 @idToma = :idToma, @marcarAusentes = :marcarAusentes,
                 @idCorrelacion = :idCorrelacion, @idUsuarioEjecutor = :idUsuarioEjecutor
            """;
    static final String SQL_CERRAR_VENCIDAS = "EXEC dbo.usp_cerrar_tomas_vencidas @idCorrelacion = :idCorrelacion";
    static final String SQL_REGISTRAR_LOTE = """
            EXEC dbo.usp_registrar_asistencias_toma
                 @idToma = :idToma, @asistenciaJSON = :asistenciaJSON,
                 @idCorrelacion = :idCorrelacion, @idUsuarioEjecutor = :idUsuarioEjecutor
            """;
    static final String SQL_TOMAS_SESION = """
            EXEC dbo.usp_consultar_tomas_sesion
                 @idUsuarioEjecutor = :idUsuarioEjecutor, @idCorrelacion = :idCorrelacion, @idSesion = :idSesion
            """;
    static final String SQL_RESUMEN_TOMAS_SESION = """
            EXEC dbo.usp_consultar_resumen_tomas_sesion
                 @idUsuarioEjecutor = :idUsuarioEjecutor, @idCorrelacion = :idCorrelacion, @idSesion = :idSesion
            """;
    static final String SQL_ASISTENCIAS = """
            EXEC dbo.usp_consultar_asistencias_toma_paginado
                 @idUsuarioEjecutor = :idUsuarioEjecutor, @idCorrelacion = :idCorrelacion, @idToma = :idToma,
                 @numeroPagina = :numeroPagina, @tamanoPagina = :tamanoPagina
            """;
    static final String SQL_FALTANTES = """
            EXEC dbo.usp_consultar_faltantes_toma_paginado
                 @idUsuarioEjecutor = :idUsuarioEjecutor, @idCorrelacion = :idCorrelacion, @idToma = :idToma,
                 @numeroPagina = :numeroPagina, @tamanoPagina = :tamanoPagina
            """;
    // PAG-SERVIDOR lote 6: toma filtrada con conteos, accion masiva, resumen y detalle de la sesion paginados en la BD.
    static final String SQL_ASISTENCIAS_FILTRADAS = """
            EXEC dbo.usp_consultar_asistencias_toma_filtrada_paginado
                 @idUsuarioEjecutor = :idUsuarioEjecutor, @idCorrelacion = :idCorrelacion, @idToma = :idToma,
                 @filtroEstado = :filtroEstado, @busqueda = :busqueda,
                 @numeroPagina = :numeroPagina, @tamanoPagina = :tamanoPagina
            """;
    static final String SQL_MARCAR_MASIVO = """
            EXEC dbo.usp_marcar_asistencias_toma_masivo
                 @idToma = :idToma, @accion = :accion,
                 @idCorrelacion = :idCorrelacion, @idUsuarioEjecutor = :idUsuarioEjecutor
            """;
    static final String SQL_RESUMEN_TOMAS_SESION_PAGINADO = """
            EXEC dbo.usp_consultar_resumen_tomas_sesion_paginado
                 @idUsuarioEjecutor = :idUsuarioEjecutor, @idCorrelacion = :idCorrelacion, @idSesion = :idSesion,
                 @busqueda = :busqueda, @numeroPagina = :numeroPagina, @tamanoPagina = :tamanoPagina
            """;
    static final String SQL_REGISTROS_SESION = """
            EXEC dbo.usp_consultar_registros_sesion_paginado
                 @idUsuarioEjecutor = :idUsuarioEjecutor, @idCorrelacion = :idCorrelacion, @idSesion = :idSesion,
                 @busqueda = :busqueda, @numeroPagina = :numeroPagina, @tamanoPagina = :tamanoPagina
            """;
    static final String HQL_TOMA = "select t from UvTomaAsistenciaEntity t where t.idToma = :idToma";

    private final EntityManager entityManager;
    private final JpaProcedureExecutor procedureExecutor;

    public TomaAsistenciaJpaRepository(final EntityManager entityManager, final JpaProcedureExecutor procedureExecutor) {
        this.entityManager = Objects.requireNonNull(entityManager, "El EntityManager de tomas es obligatorio.");
        this.procedureExecutor = Objects.requireNonNull(procedureExecutor, "El ejecutor de procedimientos es obligatorio.");
    }

    @Override
    public TomaAbierta abrir(final UUID sesionId, final String codigoModo, final UUID usuarioEjecutor) {
        final UUID correlacion = CorrelationIdContext.require();
        final Map<String, Object> parametros = new LinkedHashMap<>();
        parametros.put(P_SESION, sesionId);
        parametros.put("codigoModo", codigoModo);
        parametros.put(P_CORRELACION, correlacion);
        parametros.put(P_USUARIO, usuarioEjecutor);
        // idToma, numero, codigoModo, usaCodigoQr, fechaAperturaUtc, ventanaCierreUtc, totalTomasSesion, horasToma,
        // idTomaCerradaAnterior, numeroTomaCerradaAnterior, totalAusentesMarcadosAnterior (NULL si no se cerro ninguna)
        final List<Object> c = procedureExecutor.executeWithExtras("abrirTomaAsistencia", SQL_ABRIR, parametros, correlacion, 11).extras();
        final UUID idAnterior = NativeRowValues.uuid(c.get(8));
        final TomaCerradaAnterior anterior = idAnterior == null ? null
                : new TomaCerradaAnterior(idAnterior, NativeRowValues.entero(c.get(9)), NativeRowValues.entero(c.get(10)));
        return new TomaAbierta(NativeRowValues.uuid(c.get(0)), NativeRowValues.entero(c.get(1)), NativeRowValues.texto(c.get(2)),
                NativeRowValues.instanteUtc(c.get(4)), anterior);
    }

    @Override
    public CierreToma cerrar(final UUID tomaId, final Boolean marcarAusentes, final UUID usuarioEjecutor) {
        final UUID correlacion = CorrelationIdContext.require();
        final Map<String, Object> parametros = new LinkedHashMap<>();
        parametros.put(P_TOMA, tomaId);
        // Un BIT nulo sin tipo no tiene JdbcType resoluble: viaja como texto o NULL y SQL Server lo convierte.
        String marcarAusentesTexto = null;
        if (marcarAusentes != null) {
            marcarAusentesTexto = marcarAusentes ? "1" : "0";
        }
        parametros.put("marcarAusentes", marcarAusentesTexto);
        parametros.put(P_CORRELACION, correlacion);
        parametros.put(P_USUARIO, usuarioEjecutor);
        // idToma, idSesion, idGrupo, fechaCierreUtc, totalAusentesMarcados, totalFaltantes, yaEstabaCerrada
        final List<Object> c = procedureExecutor.executeWithExtras("cerrarTomaAsistencia", SQL_CERRAR, parametros, correlacion, 7).extras();
        return new CierreToma(NativeRowValues.uuid(c.get(0)), NativeRowValues.uuid(c.get(1)), NativeRowValues.uuid(c.get(2)),
                NativeRowValues.entero(c.get(4)), NativeRowValues.entero(c.get(5)), NativeRowValues.bit(c.get(6)));
    }

    @Override
    public List<TomaCerradaAutomaticamente> cerrarVencidas() {
        final UUID correlacion = CorrelationIdContext.require();
        return JpaQueryExecutor.execute("cerrarTomasVencidas", "No fue posible cerrar las tomas vencidas.", () -> {
            final List<Tuple> filas = tuplas(SQL_CERRAR_VENCIDAS, Map.of(P_CORRELACION, correlacion));
            final List<TomaCerradaAutomaticamente> cerradas = new ArrayList<>(filas.size());
            for (final Tuple f : filas) {
                cerradas.add(new TomaCerradaAutomaticamente(NativeRowValues.uuid(f.get(P_TOMA)), NativeRowValues.uuid(f.get(P_SESION)),
                        NativeRowValues.uuid(f.get(C_GRUPO)), NativeRowValues.entero(f.get("totalAusentesMarcados"))));
            }
            return cerradas;
        });
    }

    @Override
    public LoteRegistrado registrarLote(final UUID tomaId, final List<RegistroToma> registros, final UUID usuarioEjecutor) {
        final UUID correlacion = CorrelationIdContext.require();
        final Map<String, Object> parametros = new LinkedHashMap<>();
        parametros.put(P_TOMA, tomaId);
        parametros.put("asistenciaJSON", serializar(registros));
        parametros.put(P_CORRELACION, correlacion);
        parametros.put(P_USUARIO, usuarioEjecutor);
        // idToma, idSesion, idGrupo, totalRegistros
        final ProcedureRow fila = procedureExecutor.executeWithExtras("registrarAsistenciasToma", SQL_REGISTRAR_LOTE, parametros, correlacion, 4);
        final List<Object> c = fila.extras();
        return new LoteRegistrado(NativeRowValues.uuid(c.get(0)), NativeRowValues.uuid(c.get(1)), NativeRowValues.uuid(c.get(2)),
                NativeRowValues.entero(c.get(3)));
    }

    @Override
    public Optional<TomaAsistenciaResumen> consultarToma(final UUID tomaId) {
        return JpaQueryExecutor.execute("consultarTomaAsistencia", "No fue posible consultar la toma de asistencia.",
                () -> entityManager.createQuery(HQL_TOMA, UvTomaAsistenciaEntity.class)
                        .setParameter(P_TOMA, tomaId)
                        .getResultList().stream()
                        .findFirst()
                        .map(TomaAsistenciaJpaRepository::aResumen));
    }

    @Override
    public TomasSesionResumen consultarTomasSesion(final UUID sesionId, final UUID usuarioEjecutor) {
        final UUID correlacion = CorrelationIdContext.require();
        return JpaQueryExecutor.execute("consultarTomasSesion", "No fue posible consultar las tomas de la sesion.", () -> {
            final List<Tuple> filas = tuplas(SQL_TOMAS_SESION, Map.of(P_USUARIO, usuarioEjecutor, P_CORRELACION, correlacion,
                    P_SESION, sesionId));
            if (filas.isEmpty()) {
                throw new IllegalStateException("usp_consultar_tomas_sesion no devolvio la fila de la sesion.");
            }
            final Tuple s = filas.getFirst();
            final List<TomaAsistenciaResumen> tomas = new ArrayList<>();
            for (final Tuple f : filas) {
                if (f.get(P_TOMA) != null) {
                    tomas.add(new TomaAsistenciaResumen(NativeRowValues.uuid(f.get(P_TOMA)), NativeRowValues.uuid(f.get(P_SESION)),
                            NativeRowValues.uuid(f.get(C_GRUPO)), NativeRowValues.entero(f.get("numero")),
                            NativeRowValues.texto(f.get("codigoModo")), NativeRowValues.texto(f.get("codigoEstado")),
                            NativeRowValues.bit(f.get("estaAbierta")), NativeRowValues.bit(f.get("esImplicita")),
                            NativeRowValues.instanteUtc(f.get("fechaAperturaUtc")), NativeRowValues.instanteUtc(f.get("fechaCierreUtc")),
                            NativeRowValues.decimal2(f.get("horasToma")), NativeRowValues.entero(f.get(C_TOTAL)),
                            NativeRowValues.entero(f.get("totalPresentes")), NativeRowValues.entero(f.get("totalAusentes")),
                            NativeRowValues.entero(f.get("totalExcusas")), NativeRowValues.bit(f.get("tieneQrActivo")),
                            NativeRowValues.instanteUtc(f.get("fechaPuntoControlUtc")), NativeRowValues.entero(f.get("ordenPuntoControl")),
                            NativeRowValues.entero(f.get("minutosTramoAnterior")), NativeRowValues.entero(f.get("minutosTramoSiguiente")),
                            NativeRowValues.bit(f.get("esEditable")), NativeRowValues.instanteUtc(f.get("editableHastaUtc"))));
                }
            }
            return new TomasSesionResumen(NativeRowValues.uuid(s.get(P_SESION)), NativeRowValues.uuid(s.get(C_GRUPO)),
                    NativeRowValues.decimal2(s.get("horasSesion")), NativeRowValues.bit(s.get("estaSesionCancelada")),
                    NativeRowValues.instanteUtc(s.get("ventanaAperturaUtc")), NativeRowValues.instanteUtc(s.get("ventanaCierreUtc")),
                    NativeRowValues.bit(s.get("ventanaAbierta")), NativeRowValues.entero(s.get("maximoTomas")), tomas);
        }, excepcion -> DbCodeTranslator.traducir(excepcion, "sesion"));
    }

    @Override
    public List<ResumenTomasSesionFila> consultarResumenTomasSesion(final UUID sesionId, final UUID usuarioEjecutor) {
        final UUID correlacion = CorrelationIdContext.require();
        return JpaQueryExecutor.execute("consultarResumenTomasSesion", "No fue posible consultar el resumen de tomas de la sesion.", () -> {
            final List<Tuple> filas = tuplas(SQL_RESUMEN_TOMAS_SESION, Map.of(P_USUARIO, usuarioEjecutor, P_CORRELACION, correlacion,
                    P_SESION, sesionId));
            final List<ResumenTomasSesionFila> resumen = new ArrayList<>(filas.size());
            for (final Tuple f : filas) {
                resumen.add(resumenFila(f));
            }
            return resumen;
        }, excepcion -> DbCodeTranslator.traducir(excepcion, "sesion"));
    }

    @Override
    public PaginaResultado<AsistenciaTomaFila> consultarAsistencias(final UUID tomaId, final int numeroPagina, final int tamanoPagina,
                                                                   final UUID usuarioEjecutor) {
        final UUID correlacion = CorrelationIdContext.require();
        return JpaQueryExecutor.execute("consultarAsistenciasToma", "No fue posible consultar las asistencias de la toma.", () -> {
            final Map<String, Object> parametros = paginacion(tomaId, numeroPagina, tamanoPagina, usuarioEjecutor, correlacion);
            final List<Tuple> filas = tuplas(SQL_ASISTENCIAS, parametros);
            final List<AsistenciaTomaFila> elementos = new ArrayList<>(filas.size());
            for (final Tuple f : filas) {
                elementos.add(new AsistenciaTomaFila(NativeRowValues.uuid(f.get(C_ESTUDIANTE)),
                        NativeRowValues.texto(f.get(PARAM_NOMBRE_COMPLETO_ESTUDIANTE)), NativeRowValues.texto(f.get("codigoRazonCausa")),
                        NativeRowValues.bit(f.get("registradoPorEstudiante")), NativeRowValues.instanteUtc(f.get("fechaRegistroUtc"))));
            }
            return new PaginaResultado<>(elementos, numeroPagina, tamanoPagina, totalAunFueraDeRango(filas, numeroPagina, SQL_ASISTENCIAS, parametros));
        }, excepcion -> DbCodeTranslator.traducir(excepcion, "toma"));
    }

    @Override
    public PaginaResultado<FaltanteTomaFila> consultarFaltantes(final UUID tomaId, final int numeroPagina, final int tamanoPagina,
                                                               final UUID usuarioEjecutor) {
        final UUID correlacion = CorrelationIdContext.require();
        return JpaQueryExecutor.execute("consultarFaltantesToma", "No fue posible consultar los faltantes de la toma.", () -> {
            final Map<String, Object> parametros = paginacion(tomaId, numeroPagina, tamanoPagina, usuarioEjecutor, correlacion);
            final List<Tuple> filas = tuplas(SQL_FALTANTES, parametros);
            final List<FaltanteTomaFila> elementos = new ArrayList<>(filas.size());
            for (final Tuple f : filas) {
                elementos.add(new FaltanteTomaFila(NativeRowValues.uuid(f.get(C_ESTUDIANTE)),
                        NativeRowValues.texto(f.get(PARAM_NOMBRE_COMPLETO_ESTUDIANTE)), NativeRowValues.bit(f.get("tieneRegistro")),
                        NativeRowValues.texto(f.get("codigoRazonCausa")), NativeRowValues.bit(f.get("fueMarcadoAlCerrar"))));
            }
            return new PaginaResultado<>(elementos, numeroPagina, tamanoPagina, totalAunFueraDeRango(filas, numeroPagina, SQL_FALTANTES, parametros));
        }, excepcion -> DbCodeTranslator.traducir(excepcion, "toma"));
    }

    @Override
    public AsistenciasTomaFiltradas consultarAsistenciasFiltradas(final UUID tomaId, final String estado, final String busqueda,
                                                                 final int numeroPagina, final int tamanoPagina, final UUID usuarioEjecutor) {
        final UUID correlacion = CorrelationIdContext.require();
        return JpaQueryExecutor.execute("consultarAsistenciasTomaFiltradas", "No fue posible consultar las asistencias de la toma.", () -> {
            final Map<String, Object> parametros = paginacion(tomaId, numeroPagina, tamanoPagina, usuarioEjecutor, correlacion);
            parametros.put("filtroEstado", estado);
            parametros.put(P_BUSQUEDA, busqueda);
            final List<Tuple> filas = tuplas(SQL_ASISTENCIAS_FILTRADAS, parametros);
            final List<AsistenciaTomaFiltradaFila> elementos = new ArrayList<>(filas.size());
            for (final Tuple f : filas) {
                // Pagina vacia: el SP devuelve una fila sin estudiante que solo lleva los conteos.
                if (f.get(C_ESTUDIANTE) != null) {
                    elementos.add(new AsistenciaTomaFiltradaFila(NativeRowValues.uuid(f.get(C_ESTUDIANTE)),
                            NativeRowValues.texto(f.get(PARAM_NOMBRE_COMPLETO_ESTUDIANTE)), NativeRowValues.texto(f.get("codigoRazonCausa")),
                            NativeRowValues.bit(f.get("registradoPorEstudiante")), NativeRowValues.instanteUtc(f.get("fechaRegistroUtc")),
                            NativeRowValues.bit(f.get("esFaltante")), NativeRowValues.bit(f.get("fueMarcadoAlCerrar"))));
                }
            }
            final ConteosToma conteos = filas.isEmpty() ? ConteosToma.VACIOS : conteos(filas.getFirst());
            return new AsistenciasTomaFiltradas(new PaginaResultado<>(elementos, numeroPagina, tamanoPagina, total(filas)), conteos);
        }, excepcion -> DbCodeTranslator.traducir(excepcion, "toma"));
    }

    @Override
    public LoteRegistrado marcarMasivo(final UUID tomaId, final String accion, final UUID usuarioEjecutor) {
        final UUID correlacion = CorrelationIdContext.require();
        final Map<String, Object> parametros = new LinkedHashMap<>();
        parametros.put(P_TOMA, tomaId);
        parametros.put("accion", accion);
        parametros.put(P_CORRELACION, correlacion);
        parametros.put(P_USUARIO, usuarioEjecutor);
        // idToma, idSesion, idGrupo, totalRegistros (como el lote de la toma)
        final ProcedureRow fila = procedureExecutor.executeWithExtras("marcarAsistenciasTomaMasivo", SQL_MARCAR_MASIVO, parametros, correlacion, 4);
        final List<Object> c = fila.extras();
        return new LoteRegistrado(NativeRowValues.uuid(c.get(0)), NativeRowValues.uuid(c.get(1)), NativeRowValues.uuid(c.get(2)),
                NativeRowValues.entero(c.get(3)));
    }

    @Override
    public PaginaResultado<ResumenTomasSesionPaginadaFila> consultarResumenTomasSesionPaginado(final UUID sesionId, final String busqueda,
                                                                                              final int numeroPagina, final int tamanoPagina,
                                                                                              final UUID usuarioEjecutor) {
        final UUID correlacion = CorrelationIdContext.require();
        return JpaQueryExecutor.execute("consultarResumenTomasSesionPaginado", "No fue posible consultar el resumen de tomas de la sesion.", () -> {
            final Map<String, Object> parametros = paginacionSesion(sesionId, busqueda, numeroPagina, tamanoPagina, usuarioEjecutor, correlacion);
            final List<Tuple> filas = tuplas(SQL_RESUMEN_TOMAS_SESION_PAGINADO, parametros);
            final List<ResumenTomasSesionPaginadaFila> elementos = new ArrayList<>(filas.size());
            for (final Tuple f : filas) {
                elementos.add(new ResumenTomasSesionPaginadaFila(resumenFila(f), estadosTomas(NativeRowValues.texto(f.get("estadosTomasJson")))));
            }
            return new PaginaResultado<>(elementos, numeroPagina, tamanoPagina,
                    totalAunFueraDeRango(filas, numeroPagina, SQL_RESUMEN_TOMAS_SESION_PAGINADO, parametros));
        }, excepcion -> DbCodeTranslator.traducir(excepcion, "sesion"));
    }

    @Override
    public PaginaResultado<RegistroSesionFila> consultarRegistrosSesion(final UUID sesionId, final String busqueda, final int numeroPagina,
                                                                       final int tamanoPagina, final UUID usuarioEjecutor) {
        final UUID correlacion = CorrelationIdContext.require();
        return JpaQueryExecutor.execute("consultarRegistrosSesion", "No fue posible consultar el detalle de la sesion.", () -> {
            final Map<String, Object> parametros = paginacionSesion(sesionId, busqueda, numeroPagina, tamanoPagina, usuarioEjecutor, correlacion);
            final List<Tuple> filas = tuplas(SQL_REGISTROS_SESION, parametros);
            final List<RegistroSesionFila> elementos = new ArrayList<>(filas.size());
            for (final Tuple f : filas) {
                elementos.add(new RegistroSesionFila(NativeRowValues.uuid(f.get(C_ESTUDIANTE)), NativeRowValues.texto(f.get("documento")),
                        NativeRowValues.texto(f.get("nombreCompleto")), NativeRowValues.texto(f.get("codigoRazonCausa"))));
            }
            return new PaginaResultado<>(elementos, numeroPagina, tamanoPagina, totalAunFueraDeRango(filas, numeroPagina, SQL_REGISTROS_SESION, parametros));
        }, excepcion -> DbCodeTranslator.traducir(excepcion, "sesion"));
    }

    private static ResumenTomasSesionFila resumenFila(final Tuple f) {
        return new ResumenTomasSesionFila(NativeRowValues.uuid(f.get(C_ESTUDIANTE)),
                NativeRowValues.texto(f.get(PARAM_NOMBRE_COMPLETO_ESTUDIANTE)), NativeRowValues.entero(f.get("minutosSesion")),
                NativeRowValues.entero(f.get("minutosAsistidos")), NativeRowValues.entero(f.get("minutosFalta")),
                NativeRowValues.entero(f.get("minutosExcusa")), NativeRowValues.entero(f.get("minutosSinRegistro")),
                NativeRowValues.texto(f.get("codigoEstadoSesionEstudiante")), NativeRowValues.entero(f.get("tomasAusentes")));
    }

    private static ConteosToma conteos(final Tuple f) {
        return new ConteosToma(NativeRowValues.entero(f.get("totalEstudiantes")), NativeRowValues.entero(f.get("totalPresentes")),
                NativeRowValues.entero(f.get("totalAusentes")), NativeRowValues.entero(f.get("totalExcusas")),
                NativeRowValues.entero(f.get("totalSinRegistro")), NativeRowValues.entero(f.get("totalMarcadosAlCerrar")));
    }

    /** {@code [{"idToma":"uuid","codigo":"AN|SJC|EX|null"}]} en orden de toma; nulo o vacio = sin tomas. */
    static List<ResumenTomasSesionPaginadaFila.EstadoEnToma> estadosTomas(final String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        final List<ResumenTomasSesionPaginadaFila.EstadoEnToma> estados = new ArrayList<>();
        for (final JsonNode nodo : JSON.readTree(json)) {
            final JsonNode codigo = nodo.get("codigo");
            estados.add(new ResumenTomasSesionPaginadaFila.EstadoEnToma(UUID.fromString(nodo.get(P_TOMA).asString()),
                    codigo == null || codigo.isNull() ? null : codigo.asString()));
        }
        return estados;
    }

    private static Map<String, Object> paginacionSesion(final UUID sesionId, final String busqueda, final int numeroPagina,
                                                        final int tamanoPagina, final UUID usuarioEjecutor, final UUID correlacion) {
        final Map<String, Object> parametros = new LinkedHashMap<>();
        parametros.put(P_USUARIO, usuarioEjecutor);
        parametros.put(P_CORRELACION, correlacion);
        parametros.put(P_SESION, sesionId);
        parametros.put(P_BUSQUEDA, busqueda);
        parametros.put("numeroPagina", numeroPagina);
        parametros.put("tamanoPagina", tamanoPagina);
        return parametros;
    }

    @SuppressWarnings("unchecked")
    private List<Tuple> tuplas(final String sql, final Map<String, Object> parametros) {
        final var consulta = entityManager.createNativeQuery(sql, Tuple.class);
        parametros.forEach(consulta::setParameter);
        return consulta.getResultList();
    }

    private static Map<String, Object> paginacion(final UUID tomaId, final int numeroPagina, final int tamanoPagina,
                                                  final UUID usuarioEjecutor, final UUID correlacion) {
        final Map<String, Object> parametros = new LinkedHashMap<>();
        parametros.put(P_USUARIO, usuarioEjecutor);
        parametros.put(P_CORRELACION, correlacion);
        parametros.put(P_TOMA, tomaId);
        parametros.put("numeroPagina", numeroPagina);
        parametros.put("tamanoPagina", tamanoPagina);
        return parametros;
    }

    /**
     * E2E F2: con COUNT(*) OVER() una pagina fuera de rango (por ejemplo la ultima tras marcar todas sus filas) no trae ninguna fila y el
     * total salia 0. Si la pagina pedida es posterior a la primera y viene vacia, se repite la consulta con la pagina 1 de una fila para
     * leer el total real; el contenido sigue vacio.
     */
    private long totalAunFueraDeRango(final List<Tuple> filas, final int numeroPagina, final String sql, final Map<String, Object> parametros) {
        if (!filas.isEmpty() || numeroPagina <= 1) {
            return total(filas);
        }
        final Map<String, Object> primera = new LinkedHashMap<>(parametros);
        primera.put("numeroPagina", 1);
        primera.put("tamanoPagina", 1);
        return total(tuplas(sql, primera));
    }

    private static long total(final List<Tuple> filas) {
        return filas.isEmpty() ? 0 : NativeRowValues.entero(filas.getFirst().get(C_TOTAL));
    }

    static TomaAsistenciaResumen aResumen(final UvTomaAsistenciaEntity e) {
        return new TomaAsistenciaResumen(e.idToma(), e.idSesion(), e.idGrupo(), NativeRowValues.entero(e.numero()),
                e.codigoModo(), e.codigoEstado(), Boolean.TRUE.equals(e.estaAbierta()), Boolean.TRUE.equals(e.esImplicita()),
                e.fechaAperturaUtc() == null ? null : e.fechaAperturaUtc().toInstant(ZoneOffset.UTC),
                e.fechaCierreUtc() == null ? null : e.fechaCierreUtc().toInstant(ZoneOffset.UTC),
                NativeRowValues.decimal2(e.horasToma()), NativeRowValues.entero(e.totalRegistros()),
                NativeRowValues.entero(e.totalPresentes()), NativeRowValues.entero(e.totalAusentes()),
                NativeRowValues.entero(e.totalExcusas()), Boolean.TRUE.equals(e.tieneQrActivo()),
                NativeRowValues.instanteUtc(e.fechaPuntoControlUtc()), NativeRowValues.entero(e.ordenPuntoControl()),
                NativeRowValues.entero(e.minutosTramoAnterior()), NativeRowValues.entero(e.minutosTramoSiguiente()),
                // ATA D4: toda toma es editable mientras la ventana de la sesion este abierta; la vista no trae la ventana, asi que aqui se
                // considera editable sin fecha limite y el valor exacto (esEditable y editableHastaUtc) lo da el listado por sesion.
                true, null);
    }

    /** Exactamente {@code [{"idEstudiante":"<UUID>","estado":"<valor>"}]}, en el orden recibido (contrato 2.8.2). */
    static String serializar(final List<RegistroToma> registros) {
        final List<Map<String, String>> items = new ArrayList<>(registros.size());
        for (final RegistroToma registro : registros) {
            final Map<String, String> item = new LinkedHashMap<>();
            item.put(C_ESTUDIANTE, registro.idEstudiante().toString());
            item.put("estado", registro.estado());
            items.add(item);
        }
        return JSON.writeValueAsString(items);
    }
}
