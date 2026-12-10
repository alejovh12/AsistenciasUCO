package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository;

import co.edu.uco.asistenciasuco.application.exception.ApplicationException;
import co.edu.uco.asistenciasuco.application.exception.business.ConflictException;
import co.edu.uco.asistenciasuco.application.exception.business.ResourceNotFoundException;
import co.edu.uco.asistenciasuco.application.features.asistencia.common.PaginaResultado;
import co.edu.uco.asistenciasuco.application.features.asistencia.common.dto.ResumenAsistenciaEstudianteDTO;
import co.edu.uco.asistenciasuco.application.features.asistencia.consultarresumenasistencia.primaryports.ConsultarResumenAsistenciaGrupoInputPort;
import co.edu.uco.asistenciasuco.application.features.asistenciaqr.abrirqrtoma.primaryports.AbrirQrTomaInputPort;
import co.edu.uco.asistenciasuco.application.features.asistenciaqr.cerrarqrtoma.primaryports.CerrarQrTomaInputPort;
import co.edu.uco.asistenciasuco.application.features.asistenciaqr.common.QrTomaResumen;
import co.edu.uco.asistenciasuco.application.features.asistenciaqr.registrarasistenciaportoken.primaryports.RegistrarAsistenciaPorTokenInputPort;
import co.edu.uco.asistenciasuco.application.features.asistenciaqr.rotarqrtoma.primaryports.RotarQrTomaInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.abrirtoma.primaryports.AbrirTomaAsistenciaInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.cerrartoma.primaryports.CerrarTomaAsistenciaInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.FaltanteTomaFila;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.TomaAsistenciaResumen;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarfaltantestoma.primaryports.ConsultarFaltantesTomaInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultartomassesion.primaryports.ConsultarTomasSesionInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.registrarasistenciastoma.primaryports.RegistrarAsistenciasTomaInputPort;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmaterias.primaryports.ConsultarMateriasEstudianteInputPort;
import co.edu.uco.asistenciasuco.application.features.estudiante.consultarmaterias.primaryports.dto.MateriaEstudianteDTO;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.AsistenciaRepositoryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.dto.ConsultarAsistenciasPorGrupoRepositoryDTO;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.projection.AsistenciaRepositoryProjection;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.TomaQrCargaFixture;
import co.edu.uco.asistenciasuco.infrastructure.observability.correlation.CorrelationIdContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * CULM-001 B.2 (CONTRACT 3.11, contrato JPA/SP con SQL Server real): flujo completo por los puertos de entrada reales
 * (casos de uso + adaptadores JPA + SP): abrir toma MANUAL, lote por toma, abrir toma QR, QR (abrir, rotar, cerrar),
 * registro por PIN y por token (idempotente), faltantes, cierre con ausentes, resumen por horas del docente y del
 * estudiante y consolidado por sesion de GET /grupos/{id}/asistencias con dos tomas.
 */
@Tag("integration")
@SpringBootTest
@MockitoBean(types = JwtDecoder.class)
class TomaAsistenciaQrSqlServerIT {

    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AbrirTomaAsistenciaInputPort abrirToma;
    @Autowired private ConsultarTomasSesionInputPort consultarTomas;
    @Autowired private RegistrarAsistenciasTomaInputPort registrarLote;
    @Autowired private CerrarTomaAsistenciaInputPort cerrarToma;
    @Autowired private ConsultarFaltantesTomaInputPort faltantes;
    @Autowired private AbrirQrTomaInputPort abrirQr;
    @Autowired private RotarQrTomaInputPort rotarQr;
    @Autowired private CerrarQrTomaInputPort cerrarQr;
    @Autowired private RegistrarAsistenciaPorTokenInputPort registrarPorToken;
    @Autowired private ConsultarResumenAsistenciaGrupoInputPort resumenGrupo;
    @Autowired private ConsultarMateriasEstudianteInputPort materias;
    @Autowired private AsistenciaRepositoryPort asistencias;

    private TomaQrCargaFixture fixture;

    @BeforeEach
    void preparar() {
        CorrelationIdContext.set(UUID.randomUUID());
        fixture = new TomaQrCargaFixture(jdbcTemplate).crear(1, 3);
    }

    @AfterEach
    void limpiar() {
        try {
            fixture.limpiar();
        } finally {
            CorrelationIdContext.clear();
        }
    }

    @Test
    void flujo_completo_de_tomas_qr_faltantes_y_resumen_por_horas() {
        final TomaQrCargaFixture.GrupoCarga grupo = fixture.grupos().getFirst();
        final UUID docente = fixture.docenteUsuario();
        final TomaQrCargaFixture.Estudiante e1 = grupo.estudiantes().get(0);
        final TomaQrCargaFixture.Estudiante e2 = grupo.estudiantes().get(1);
        final TomaQrCargaFixture.Estudiante e3 = grupo.estudiantes().get(2);

        // Toma 1 MANUAL con el lote por toma.
        final TomaAsistenciaResumen manual = abrirToma.execute(new AbrirTomaAsistenciaInputPort.Comando(grupo.sesion(), "MANUAL", docente)).toma();
        assertEquals(1, manual.numero());
        assertEquals("MANUAL", manual.modo());
        assertTrue(manual.estaAbierta());
        registrarLote.execute(new RegistrarAsistenciasTomaInputPort.Comando(manual.idToma(), List.of(
                new RegistrarAsistenciasTomaInputPort.Registro(e1.estudiante(), "AN"),
                new RegistrarAsistenciasTomaInputPort.Registro(e2.estudiante(), "AN"),
                new RegistrarAsistenciasTomaInputPort.Registro(e3.estudiante(), "SJC")), docente));
        final CerrarTomaAsistenciaInputPort.Resultado cierreManual = cerrarToma.execute(
                new CerrarTomaAsistenciaInputPort.Comando(manual.idToma(), null, docente));
        assertFalse(cierreManual.yaEstabaCerrada());
        assertFalse(cierreManual.toma().estaAbierta());
        assertTrue(cerrarToma.execute(new CerrarTomaAsistenciaInputPort.Comando(manual.idToma(), null, docente)).yaEstabaCerrada());

        // Toma 2 QR: abrir, rotar, registrar por PIN y por token (idempotente), cerrar marcando ausentes.
        final TomaAsistenciaResumen tomaQr = abrirToma.execute(new AbrirTomaAsistenciaInputPort.Comando(grupo.sesion(), "QR", docente)).toma();
        assertEquals(2, tomaQr.numero());
        final QrTomaResumen qr = abrirQr.execute(new AbrirQrTomaInputPort.Comando(tomaQr.idToma(), docente));
        assertEquals(6, qr.pin().length());
        assertTrue(qr.urlAsistencia().contains("/app/asistencia/qr?t="));
        final QrTomaResumen rotado = rotarQr.execute(new RotarQrTomaInputPort.Comando(tomaQr.idToma(), docente));
        final String token = rotado.urlAsistencia().substring(rotado.urlAsistencia().indexOf("?t=") + 3);

        final RegistrarAsistenciaPorTokenInputPort.Resultado porPin = registrarPorToken.execute(
                new RegistrarAsistenciaPorTokenInputPort.Comando(null, rotado.pin(), "127.0.0.1", e1.usuario()));
        assertFalse(porPin.yaRegistrado());
        assertEquals(2, porPin.numeroToma());
        assertNotNull(porPin.mensaje());
        assertTrue(registrarPorToken.execute(
                new RegistrarAsistenciaPorTokenInputPort.Comando(token, null, "127.0.0.1", e1.usuario())).yaRegistrado());
        final var comandoPinInvalido = new RegistrarAsistenciaPorTokenInputPort.Comando(null,
                "000000".equals(rotado.pin()) ? "111111" : "000000", "127.0.0.1", e2.usuario());
        assertEquals("AQR_001", assertThrows(ResourceNotFoundException.class,
                () -> registrarPorToken.execute(comandoPinInvalido)).getCode());

        final PaginaResultado<FaltanteTomaFila> antes = faltantes.execute(new ConsultarFaltantesTomaInputPort.Consulta(tomaQr.idToma(), 1, 50, docente));
        assertEquals(2, antes.totalElementos());

        cerrarQr.execute(new CerrarQrTomaInputPort.Comando(tomaQr.idToma(), docente));
        final var comandoQrCerrado = new RegistrarAsistenciaPorTokenInputPort.Comando(token, null, "127.0.0.1", e2.usuario());
        assertEquals("AQR_001", assertThrows(ApplicationException.class,
                () -> registrarPorToken.execute(comandoQrCerrado)).getCode());

        final CerrarTomaAsistenciaInputPort.Resultado cierreQr = cerrarToma.execute(
                new CerrarTomaAsistenciaInputPort.Comando(tomaQr.idToma(), null, docente));
        assertEquals(2, cierreQr.totalAusentesMarcados());
        assertEquals(3, cierreQr.toma().totalRegistros());

        final ConsultarTomasSesionInputPort.Resultado tomas = consultarTomas.execute(new ConsultarTomasSesionInputPort.Consulta(grupo.sesion(), docente));
        assertEquals(2, tomas.tomas().tomas().size());
        assertTrue(tomas.tomas().ventanaAbierta());
        // DEC-066 (puntos de control): el tope es el parametro TOMA_ASISTENCIA/MAXIMO_TOMAS_POR_SESION (20 desde la
        // migracion 37, antes 4). Se compara contra el valor vigente de la BD y contra el valor aprobado.
        final Integer topeParametro = jdbcTemplate.queryForObject(
                "SELECT CAST(valor AS INT) FROM dbo.uv_parametro WHERE grupo = 'TOMA_ASISTENCIA' AND clave = 'MAXIMO_TOMAS_POR_SESION'",
                Integer.class);
        assertEquals(20, topeParametro);
        assertEquals(topeParametro, tomas.tomas().maximoTomas());

        // GET /grupos/{id}/asistencias: una fila por estudiante y sesion con el estado consolidado (e1: AN+AN, e2: AN+SJC, e3: SJC+SJC).
        final List<AsistenciaRepositoryProjection> filas = asistencias.consultarAsistenciasPorGrupo(
                new ConsultarAsistenciasPorGrupoRepositoryDTO(grupo.grupo(), null, docente));
        assertEquals(3, filas.size());
        assertEquals("AN", estadoDe(filas, e1.estudiante()));
        assertEquals("SJC", estadoDe(filas, e2.estudiante()));
        assertEquals("SJC", estadoDe(filas, e3.estudiante()));

        // Resumenes por horas: la sesion aun no vencio, el dictado lo decide la vista (DEC-024); la forma es completa.
        final PaginaResultado<ResumenAsistenciaEstudianteDTO> sabana = resumenGrupo.execute(
                new ConsultarResumenAsistenciaGrupoInputPort.Consulta(grupo.grupo(), null, null, docente));
        assertEquals(3, sabana.totalElementos());
        assertNotNull(sabana.elementos().getFirst().indicadores().horasDictadas());
        final List<MateriaEstudianteDTO> materiasE1 = materias.execute(e1.usuario());
        assertEquals(1, materiasE1.size());
        assertNotNull(materiasE1.getFirst().indicadores());
    }

    @Test
    void abrir_una_toma_con_otra_abierta_cierra_la_anterior_y_marca_faltas_a_quien_no_tiene_marca() {
        final TomaQrCargaFixture.GrupoCarga grupo = fixture.grupos().getFirst();
        final UUID docente = fixture.docenteUsuario();
        final TomaQrCargaFixture.Estudiante e1 = grupo.estudiantes().getFirst();
        final AbrirTomaAsistenciaInputPort.Resultado primera = abrirToma.execute(
                new AbrirTomaAsistenciaInputPort.Comando(grupo.sesion(), "MANUAL", docente));
        assertNull(primera.tomaCerradaAnterior());
        registrarLote.execute(new RegistrarAsistenciasTomaInputPort.Comando(primera.toma().idToma(), List.of(
                new RegistrarAsistenciasTomaInputPort.Registro(e1.estudiante(), "AN")), docente));

        // E2E P2 (V2B-112, migracion 116): una toma abierta hace menos de TOMA_ASISTENCIA/SEGUNDOS_MINIMOS_ENTRE_TOMAS no se cierra para
        // abrir otra (TOM_013; el doble clic dejaba la primera cerrada con todos en falta). El docente espera ese intervalo y repite.
        final ConflictException recienAbierta = assertThrows(ConflictException.class, () -> abrirToma.execute(
                new AbrirTomaAsistenciaInputPort.Comando(grupo.sesion(), "QR", docente)));
        assertEquals("TOM_013", recienAbierta.getCode());
        esperarIntervaloEntreTomas();

        final AbrirTomaAsistenciaInputPort.Resultado segunda = abrirToma.execute(
                new AbrirTomaAsistenciaInputPort.Comando(grupo.sesion(), "QR", docente));

        assertEquals(2, segunda.toma().numero());
        assertTrue(segunda.toma().estaAbierta());
        assertNotNull(segunda.tomaCerradaAnterior());
        assertEquals(primera.toma().idToma(), segunda.tomaCerradaAnterior().idToma());
        assertEquals(1, segunda.tomaCerradaAnterior().numero());
        assertEquals(2, segunda.tomaCerradaAnterior().totalAusentesMarcados());
        assertTrue(cerrarToma.execute(new CerrarTomaAsistenciaInputPort.Comando(primera.toma().idToma(), null, docente)).yaEstabaCerrada());
    }

    /** Espera el minimo entre tomas del parametro (5 s en el seed) mas un segundo de margen; el SP compara con SYSUTCDATETIME(). */
    private void esperarIntervaloEntreTomas() {
        final Integer segundos = jdbcTemplate.queryForObject(
                "SELECT CAST(valor AS INT) FROM dbo.uv_parametro WHERE grupo = 'TOMA_ASISTENCIA' AND clave = 'SEGUNDOS_MINIMOS_ENTRE_TOMAS'",
                Integer.class);
        assertNotNull(segundos, "Falta el parametro TOMA_ASISTENCIA/SEGUNDOS_MINIMOS_ENTRE_TOMAS");
        try {
            Thread.sleep((segundos + 1L) * 1000L);
        } catch (final InterruptedException interrupcion) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Se interrumpio la espera entre tomas", interrupcion);
        }
    }

    private static String estadoDe(final List<AsistenciaRepositoryProjection> filas, final UUID estudiante) {
        return filas.stream().filter(f -> f.getEstudiante().equals(estudiante)).findFirst().orElseThrow().getEstado();
    }
}
