package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.error;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import co.edu.uco.asistenciasuco.application.exception.ApplicationException;
import co.edu.uco.asistenciasuco.application.exception.business.ConflictException;
import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import co.edu.uco.asistenciasuco.crosscutting.exception.ErrorKind;
import jakarta.persistence.PersistenceException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TD-007, revision independiente: origen nativo de los conflictos, 2628/1222, nivel del log y ciclos en la cadena de causas. */
class DbExceptionTranslatorTd007RevisionTest {

    private final ListAppender<ILoggingEvent> captura = new ListAppender<>();
    private final Logger logger = (Logger) LoggerFactory.getLogger(DbExceptionTranslator.class);

    @BeforeEach
    void instalarAppender() {
        captura.start();
        logger.addAppender(captura);
    }

    @AfterEach
    void retirarAppender() {
        logger.detachAppender(captura);
    }

    private static String detalle(final int numero) {
        return "DBCODE=SYS_001|[CORRELATION_ID=3F2A][ORIGEN=BASE_DATOS][TYPE=ERROR][NUMBER=" + numero
                + "][SEVERITY=14][STATE=1][PROCEDURE=usp_x][LINE=10][MESSAGE=m]";
    }

    private static void fallo(final String tecnico) {
        DbExceptionTranslator.throwIfFailed(false, "irrelevante", tecnico, "corr", "operacionPrueba");
    }

    private static PersistenceException nativo(final int numero) {
        return new PersistenceException("x", new SQLException("m", "S0001", numero));
    }

    // 1. El conflicto de origen nativo lleva su propio codigo (409 hacia el cliente), distinto del conflicto de negocio.

    @ParameterizedTest
    @ValueSource(ints = {2627, 2601, 547})
    void conflicto_nativo_por_sys_001_lleva_codigo_propio(final int numero) {
        final ConflictException e = assertThrows(ConflictException.class, () -> fallo(detalle(numero)));

        assertEquals("ERR_DB_CONFLICTO_NATIVO", e.getCode());
        assertEquals(ErrorKind.CONFLICT, e.getErrorDefinition().orElseThrow().kind());
    }

    @ParameterizedTest
    @ValueSource(ints = {2627, 2601, 547})
    void conflicto_nativo_en_sp_de_lectura_lleva_codigo_propio(final int numero) {
        final RuntimeException e = DbExceptionTranslator.translateNativeError(nativo(numero)).orElseThrow();

        assertEquals("ERR_DB_CONFLICTO_NATIVO", assertInstanceOf(ConflictException.class, e).getCode());
        assertTrue(((ConflictException) e).esDeOrigenNativo());
    }

    @Test
    void un_conflicto_de_negocio_no_es_de_origen_nativo() {
        assertTrue(!new ConflictException("duplicado").esDeOrigenNativo());
    }

    // 2. 2628 (truncamiento en compatibilidad 160) igual que 8152.

    @Test
    void truncamiento_2628_por_sys_001_es_validacion() {
        assertInstanceOf(ValidationException.class, assertThrows(ApplicationException.class, () -> fallo(detalle(2628))));
    }

    @Test
    void truncamiento_2628_en_sp_de_lectura_es_validacion() {
        assertInstanceOf(ValidationException.class, DbExceptionTranslator.translateNativeError(nativo(2628)).orElseThrow());
    }

    // 5. 1222 (lock timeout) como 1205.

    @ParameterizedTest
    @ValueSource(ints = {1205, 1222})
    void bloqueos_son_503_reintentables_por_ambos_caminos(final int numero) {
        final ApplicationException porComando = assertThrows(ApplicationException.class, () -> fallo(detalle(numero)));
        final RuntimeException porLectura = DbExceptionTranslator.translateNativeError(nativo(numero)).orElseThrow();

        assertEquals("ERR_BD_NO_DISPONIBLE", porComando.getCode());
        assertEquals("ERR_BD_NO_DISPONIBLE", ((ApplicationException) porLectura).getCode());
    }

    // 3. Todo SYS_001 y todo error nativo traducido se registra en ERROR con el numero.

    @ParameterizedTest
    @ValueSource(ints = {515, 2627, 1205, 8152})
    void sys_001_se_registra_en_error_con_el_numero(final int numero) {
        assertThrows(RuntimeException.class, () -> fallo(detalle(numero)));

        final List<ILoggingEvent> eventos = captura.list;
        assertEquals(1, eventos.size(), eventos.toString());
        assertEquals(Level.ERROR, eventos.getFirst().getLevel());
        assertTrue(eventos.getFirst().getFormattedMessage().contains(String.valueOf(numero)), eventos.getFirst().getFormattedMessage());
    }

    @Test
    void sys_001_sin_numero_tambien_se_registra_en_error() {
        assertThrows(RuntimeException.class, () -> fallo("DBCODE=SYS_001|sin campo"));

        assertEquals(Level.ERROR, captura.list.getFirst().getLevel());
    }

    @ParameterizedTest
    @ValueSource(ints = {2627, 1205, 8152, 9820})
    void error_nativo_traducido_en_sp_de_lectura_se_registra_en_error_con_el_numero(final int numero) {
        DbExceptionTranslator.translateNativeError(nativo(numero)).orElseThrow();

        assertEquals(1, captura.list.size());
        assertEquals(Level.ERROR, captura.list.getFirst().getLevel());
        assertTrue(captura.list.getFirst().getFormattedMessage().contains(String.valueOf(numero)));
    }

    // 4. Ciclos y cadena SQLException.getNextException().

    @Test
    void un_ciclo_en_la_cadena_de_causas_no_cuelga_el_recorrido() {
        final PersistenceException a = new PersistenceException("a");
        final PersistenceException b = new PersistenceException("b");
        a.initCause(b);
        b.initCause(a);

        final Optional<RuntimeException> resultado = assertTimeoutPreemptively(Duration.ofSeconds(5),
                () -> DbExceptionTranslator.translateNativeError(a));

        assertTrue(resultado.isEmpty());
    }

    @Test
    void el_numero_nativo_se_encuentra_tambien_en_la_cadena_next_exception() {
        final SQLException primera = new SQLException("x", "S0001", 0);
        primera.setNextException(new SQLException("y", "S0001", 2627));

        final RuntimeException e = DbExceptionTranslator.translateNativeError(new PersistenceException("z", primera)).orElseThrow();

        assertInstanceOf(ConflictException.class, e);
    }

    @Test
    void un_ciclo_en_next_exception_no_cuelga_el_recorrido() {
        final SQLException a = new SQLException("a", "S0001", 0);
        final SQLException b = new SQLException("b", "S0001", 0);
        a.setNextException(b);
        b.setNextException(a);

        assertTrue(assertTimeoutPreemptively(Duration.ofSeconds(5),
                () -> DbExceptionTranslator.translateNativeError(new PersistenceException("z", a))).isEmpty());
    }
}
