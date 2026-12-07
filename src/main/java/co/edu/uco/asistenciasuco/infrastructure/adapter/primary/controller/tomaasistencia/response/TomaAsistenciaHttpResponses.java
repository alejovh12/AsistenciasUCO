package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.tomaasistencia.response;

import co.edu.uco.asistenciasuco.application.features.asistencia.common.PaginaResultado;
import co.edu.uco.asistenciasuco.application.features.asistencia.common.dto.IndicadoresAsistenciaDTO;
import co.edu.uco.asistenciasuco.application.features.asistencia.common.dto.MarcaInasistenciaDTO;
import co.edu.uco.asistenciasuco.application.features.asistencia.common.dto.ResumenAsistenciaEstudianteDTO;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.abrirtoma.primaryports.AbrirTomaAsistenciaInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.cerrartoma.primaryports.CerrarTomaAsistenciaInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.AsistenciaTomaFila;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.AsistenciaTomaFiltradaFila;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.AsistenciasTomaFiltradas;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.ConteosToma;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.FaltanteTomaFila;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.RegistroSesionFila;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.ResumenTomasSesionFila;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.ResumenTomasSesionPaginadaFila;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.TomaAsistenciaResumen;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultartomassesion.primaryports.ConsultarTomasSesionInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.marcarasistenciastomamasivo.primaryports.MarcarAsistenciasTomaMasivoInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.registrarasistenciastoma.primaryports.RegistrarAsistenciasTomaInputPort;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.response.ApiPageResponse;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.response.CancelacionSesionResponse;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * CULM-001 B.2 (contrato 3.2.5 y 3.2.8): cuerpos HTTP de las tomas y del resumen por horas. Instantes UTC ISO-8601 con
 * {@code Z}; horas y porcentajes con 2 decimales (ya redondeados por el adaptador). Los nulos se serializan.
 */
public final class TomaAsistenciaHttpResponses {

    private TomaAsistenciaHttpResponses() {
    }

    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record TomaAsistenciaResponse(UUID idToma, UUID idSesion, UUID idGrupo, int numero, String modo, String estado,
                                         boolean esImplicita, String fechaAperturaUtc, String fechaCierreUtc, BigDecimal horasToma,
                                         int totalRegistros, int totalPresentes, int totalAusentes, int totalExcusas,
                                         boolean tieneQrActivo, String fechaPuntoControlUtc, int ordenPuntoControl,
                                         int minutosTramoAnterior, int minutosTramoSiguiente, boolean esEditable,
                                         String editableHastaUtc, TomaCerradaAnteriorResponse tomaCerradaAnterior) {

        public static TomaAsistenciaResponse from(final TomaAsistenciaResumen t) {
            return from(t, null);
        }

        public static TomaAsistenciaResponse from(final TomaAsistenciaResumen t, final TomaCerradaAnteriorResponse anterior) {
            return new TomaAsistenciaResponse(t.idToma(), t.idSesion(), t.idGrupo(), t.numero(), t.modo(), t.estado(),
                    t.esImplicita(), utc(t.fechaAperturaUtc()), utc(t.fechaCierreUtc()), t.horasToma(), t.totalRegistros(),
                    t.totalPresentes(), t.totalAusentes(), t.totalExcusas(), t.tieneQrActivo(), utc(t.fechaPuntoControlUtc()),
                    t.ordenPuntoControl(), t.minutosTramoAnterior(), t.minutosTramoSiguiente(), t.esEditable(),
                    utc(t.editableHastaUtc()), anterior);
        }
    }

    /** D9: toma que la apertura cerro sola; solo en la respuesta de abrir (en lecturas queda nulo). */
    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record TomaCerradaAnteriorResponse(UUID idToma, int numero, int totalAusentesMarcados) {

        public static TomaCerradaAnteriorResponse from(final AbrirTomaAsistenciaInputPort.TomaCerradaAnterior a) {
            return a == null ? null : new TomaCerradaAnteriorResponse(a.idToma(), a.numero(), a.totalAusentesMarcados());
        }
    }

    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record VentanaResponse(String aperturaUtc, String cierreUtc, boolean abierta) {
    }

    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record TomasSesionResponse(UUID idSesion, String estado, CancelacionSesionResponse cancelacion, VentanaResponse ventana,
                                      BigDecimal horasSesion, int maximoTomas, List<TomaAsistenciaResponse> tomas) {

        public static TomasSesionResponse from(final ConsultarTomasSesionInputPort.Resultado r) {
            return new TomasSesionResponse(r.tomas().idSesion(), r.estado().name(), CancelacionSesionResponse.from(r.cancelacion()),
                    new VentanaResponse(utc(r.tomas().ventanaAperturaUtc()), utc(r.tomas().ventanaCierreUtc()), r.tomas().ventanaAbierta()),
                    r.tomas().horasSesion(), r.tomas().maximoTomas(),
                    r.tomas().tomas().stream().map(TomaAsistenciaResponse::from).toList());
        }
    }

    /** PC (puntos de control): resumen de un estudiante en la sesion, en minutos; {@code estado} es el de la sesion para el estudiante. */
    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record ResumenTomasEstudianteResponse(UUID estudianteId, String nombreCompleto, int minutosSesion, int minutosAsistidos,
                                                 int minutosFalta, int minutosExcusa, int minutosSinRegistro, String estado,
                                                 int tomasAusentes) {

        public static ResumenTomasEstudianteResponse from(final ResumenTomasSesionFila f) {
            return new ResumenTomasEstudianteResponse(f.idEstudiante(), f.nombreCompleto(), f.minutosSesion(), f.minutosAsistidos(),
                    f.minutosFalta(), f.minutosExcusa(), f.minutosSinRegistro(), f.estado(), f.tomasAusentes());
        }
    }

    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record CierreTomaResponse(TomaAsistenciaResponse toma, int totalAusentesMarcados, int totalFaltantes, boolean yaEstabaCerrada) {

        public static CierreTomaResponse from(final CerrarTomaAsistenciaInputPort.Resultado r) {
            return new CierreTomaResponse(TomaAsistenciaResponse.from(r.toma()), r.totalAusentesMarcados(), r.totalFaltantes(),
                    r.yaEstabaCerrada());
        }
    }

    public record LoteTomaResponse(UUID idToma, UUID idSesion, int totalRegistros) {

        public static LoteTomaResponse from(final RegistrarAsistenciasTomaInputPort.Resultado r) {
            return new LoteTomaResponse(r.idToma(), r.idSesion(), r.totalRegistros());
        }
    }

    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record AsistenciaTomaResponse(UUID estudianteId, String nombreCompleto, String estado, boolean registradoPorEstudiante,
                                         String fechaRegistroUtc) {

        public static AsistenciaTomaResponse from(final AsistenciaTomaFila f) {
            return new AsistenciaTomaResponse(f.estudianteId(), f.nombreCompleto(), f.estado(), f.registradoPorEstudiante(),
                    utc(f.fechaRegistroUtc()));
        }
    }

    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record FaltanteTomaResponse(UUID estudianteId, String nombreCompleto, boolean tieneRegistro, String estado,
                                       boolean marcadoAlCerrar) {

        public static FaltanteTomaResponse from(final FaltanteTomaFila f) {
            return new FaltanteTomaResponse(f.estudianteId(), f.nombreCompleto(), f.tieneRegistro(), f.estado(), f.marcadoAlCerrar());
        }
    }

    /** Resumen del estudiante en la sabana del docente: identificacion mas los indicadores por horas (contrato 3.2.8). */
    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record ResumenAsistenciaEstudianteResponse(UUID estudianteId, String nombreCompleto, String codigoEstadoEstudiante,
                                                      int sesionesEjecutadas, BigDecimal horasDictadas, BigDecimal horasAsistidas,
                                                      BigDecimal horasFalta, BigDecimal horasExcusa, BigDecimal horasSinRegistro,
                                                      BigDecimal porcentajeInasistencia, BigDecimal porcentajeAsistencia,
                                                      String codigoPermanencia, BigDecimal umbralAdvertencia, BigDecimal umbralPerdida,
                                                      MarcaResponse marca, BigDecimal horasPeriodo) {

        public static ResumenAsistenciaEstudianteResponse from(final ResumenAsistenciaEstudianteDTO r) {
            final IndicadoresAsistenciaDTO i = r.indicadores();
            return new ResumenAsistenciaEstudianteResponse(r.estudianteId(), r.nombreCompleto(), r.codigoEstadoEstudiante(),
                    i.sesionesEjecutadas(), i.horasDictadas(), i.horasAsistidas(), i.horasFalta(), i.horasExcusa(),
                    i.horasSinRegistro(), i.porcentajeInasistencia(), i.porcentajeAsistencia(), i.codigoPermanencia(),
                    i.umbralAdvertencia(), i.umbralPerdida(), MarcaResponse.from(r.marca()), i.horasPeriodo());
        }
    }

    /** CULM-001 C.1 (contrato 3.2 "marca"): alertas vigentes y revision de cancelacion; {@code null} si no hay ninguna. */
    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record MarcaResponse(boolean advertenciaVigente, String fechaAdvertenciaUtc, boolean perdidaVigente, String fechaPerdidaUtc,
                                RevisionMarcaResponse revision) {

        public static MarcaResponse from(final MarcaInasistenciaDTO m) {
            return m == null ? null : new MarcaResponse(m.advertenciaVigente(), utc(m.fechaAdvertenciaUtc()), m.perdidaVigente(),
                    utc(m.fechaPerdidaUtc()), RevisionMarcaResponse.from(m.revision()));
        }
    }

    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record RevisionMarcaResponse(UUID id, String estado, String nombreEstado, boolean requiereAccionDocente,
                                        String perfilResolutorActual, List<String> accionesPermitidas) {

        public static RevisionMarcaResponse from(final MarcaInasistenciaDTO.RevisionMarcaDTO r) {
            return r == null ? null : new RevisionMarcaResponse(r.id(), r.estado(), r.nombreEstado(), r.requiereAccionDocente(),
                    r.perfilResolutorActual(), r.accionesPermitidas());
        }
    }

    public static <T, R> ApiPageResponse<R> pagina(final PaginaResultado<T> pagina, final Function<T, R> mapper) {
        return ApiPageResponse.of(pagina.elementos().stream().map(mapper).toList(), pagina.numeroPagina(), pagina.tamanoPagina(),
                pagina.totalElementos());
    }

    /** PAG-SERVIDOR lote 6: fila de la toma filtrada en la BD, con las banderas de pendiente de validar. */
    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record AsistenciaTomaFiltradaResponse(UUID estudianteId, String nombreCompleto, String estado, boolean registradoPorEstudiante,
                                                 String fechaRegistroUtc, boolean esFaltante, boolean fueMarcadoAlCerrar) {

        public static AsistenciaTomaFiltradaResponse from(final AsistenciaTomaFiltradaFila f) {
            return new AsistenciaTomaFiltradaResponse(f.estudianteId(), f.nombreCompleto(), f.estado(), f.registradoPorEstudiante(),
                    utc(f.fechaRegistroUtc()), f.esFaltante(), f.fueMarcadoAlCerrar());
        }
    }

    /** PAG-SERVIDOR lote 6: conteos de toda la toma (sin filtro ni busqueda). */
    public record ConteosTomaResponse(int totalEstudiantes, int totalPresentes, int totalAusentes, int totalExcusas, int totalSinRegistro,
                                      int totalMarcadosAlCerrar) {

        public static ConteosTomaResponse from(final ConteosToma c) {
            return new ConteosTomaResponse(c.totalEstudiantes(), c.totalPresentes(), c.totalAusentes(), c.totalExcusas(),
                    c.totalSinRegistro(), c.totalMarcadosAlCerrar());
        }
    }

    /** PAG-SERVIDOR lote 6: misma forma que {@link ApiPageResponse} mas {@code conteos}. */
    public record AsistenciasTomaFiltradasResponse(boolean exitoso, List<AsistenciaTomaFiltradaResponse> elementos, int numeroPagina,
                                                   int tamanoPagina, long totalElementos, int totalPaginas, ConteosTomaResponse conteos) {

        public static AsistenciasTomaFiltradasResponse from(final AsistenciasTomaFiltradas r) {
            final ApiPageResponse<AsistenciaTomaFiltradaResponse> pagina = pagina(r.pagina(), AsistenciaTomaFiltradaResponse::from);
            return new AsistenciasTomaFiltradasResponse(true, pagina.elementos(), pagina.numeroPagina(), pagina.tamanoPagina(),
                    pagina.totalElementos(), pagina.totalPaginas(), ConteosTomaResponse.from(r.conteos()));
        }
    }

    /** PAG-SERVIDOR lote 6: resultado de la accion masiva ({@code totalRegistros}: estudiantes cambiados). */
    public record AccionMasivaTomaResponse(UUID idToma, UUID idSesion, int totalRegistros) {

        public static AccionMasivaTomaResponse from(final MarcarAsistenciasTomaMasivoInputPort.Resultado r) {
            return new AccionMasivaTomaResponse(r.idToma(), r.idSesion(), r.totalRegistros());
        }
    }

    /** PAG-SERVIDOR lote 6: estado del estudiante en una toma de la sesion ({@code estado} nulo sin registro). */
    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record EstadoEnTomaResponse(UUID tomaId, String estado) {
    }

    /** PAG-SERVIDOR lote 6: fila del resumen paginado = {@link ResumenTomasEstudianteResponse} mas el estado en cada toma. */
    public record ResumenTomasEstudiantePaginadoResponse(UUID estudianteId, String nombreCompleto, int minutosSesion, int minutosAsistidos,
                                                         int minutosFalta, int minutosExcusa, int minutosSinRegistro, String estado,
                                                         int tomasAusentes, List<EstadoEnTomaResponse> tomas) {

        public static ResumenTomasEstudiantePaginadoResponse from(final ResumenTomasSesionPaginadaFila fila) {
            final ResumenTomasSesionFila f = fila.resumen();
            return new ResumenTomasEstudiantePaginadoResponse(f.idEstudiante(), f.nombreCompleto(), f.minutosSesion(), f.minutosAsistidos(),
                    f.minutosFalta(), f.minutosExcusa(), f.minutosSinRegistro(), f.estado(), f.tomasAusentes(),
                    fila.estadosTomas().stream().map(e -> new EstadoEnTomaResponse(e.idToma(), e.estado())).toList());
        }
    }

    /** PAG-SERVIDOR lote 6: estudiante del detalle de la sesion con su ultimo registro ({@code estado} nulo sin registro). */
    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record RegistroSesionResponse(UUID estudianteId, String documento, String nombreCompleto, String estado) {

        public static RegistroSesionResponse from(final RegistroSesionFila f) {
            return new RegistroSesionResponse(f.estudianteId(), f.documento(), f.nombreCompleto(), f.estado());
        }
    }

    static String utc(final Instant instante) {
        return instante == null ? null : instante.toString();
    }
}
