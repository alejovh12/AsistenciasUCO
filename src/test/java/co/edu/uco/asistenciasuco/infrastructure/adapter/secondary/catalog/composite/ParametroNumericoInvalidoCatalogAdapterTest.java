package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.catalog.composite;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import co.edu.uco.asistenciasuco.application.secondaryports.catalog.ParameterCatalogPort;
import co.edu.uco.asistenciasuco.infrastructure.observability.correlation.CorrelationIdContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * H-36 (E2E 2026-11-30): el Catalogo de Parametros externo guarda "abc", "-5" o "0" en un limite numerico. El decorador de
 * parametros es el unico punto de lectura: un valor no numerico o fuera de rango de un parametro numerico con valor por
 * defecto rige el valor por defecto y escribe un WARN con el correlationId (sin el valor leido).
 */
@DisplayName("H-36 - parametros numericos invalidos del catalogo")
class ParametroNumericoInvalidoCatalogAdapterTest {

    private static final String GRUPO = "MATRICULA_QR";
    private static final String CLAVE = "LIMITE_IP_POR_MINUTO";

    private final ParameterCatalogPort delegado = mock(ParameterCatalogPort.class);
    private final ParametroConValorPorDefectoCatalogAdapter adapter = new ParametroConValorPorDefectoCatalogAdapter(delegado);
    private final Logger logger = (Logger) LoggerFactory.getLogger(ParametroConValorPorDefectoCatalogAdapter.class);
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    @BeforeEach
    void capturarLogs() {
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void liberarLogs() {
        logger.detachAppender(appender);
        CorrelationIdContext.clear();
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "-5", "0", "", "  ", "1.5", "99999999999", "100001"})
    void un_valor_no_numerico_o_fuera_de_rango_usa_el_valor_por_defecto_y_avisa_con_el_correlation_id(final String guardado) {
        final UUID correlationId = UUID.randomUUID();
        CorrelationIdContext.set(correlationId);
        when(delegado.getParameter(GRUPO, CLAVE)).thenReturn(Optional.of(guardado));

        assertEquals(Optional.of("20"), adapter.getParameter(GRUPO, CLAVE));
        assertEquals(20, adapter.getParameterAs(GRUPO, CLAVE, Integer.class));

        final ILoggingEvent aviso = appender.list.getFirst();
        assertEquals(Level.WARN, aviso.getLevel());
        final String mensaje = aviso.getFormattedMessage();
        assertTrue(mensaje.contains(GRUPO + ":" + CLAVE), mensaje);
        assertTrue(mensaje.contains(correlationId.toString()), mensaje);
        assertTrue(guardado.isBlank() || !mensaje.contains("valor=" + guardado), "el aviso no repite el valor leido");
    }

    @ParameterizedTest
    @ValueSource(strings = {"1", "7", " 15 ", "100000"})
    void un_valor_numerico_dentro_de_rango_se_respeta(final String guardado) {
        when(delegado.getParameter(GRUPO, CLAVE)).thenReturn(Optional.of(guardado));

        assertEquals(Optional.of(guardado), adapter.getParameter(GRUPO, CLAVE));
        assertTrue(appender.list.isEmpty(), "un valor valido no escribe avisos");
    }

    @Test
    void el_bandera_de_correccion_de_documento_solo_admite_cero_o_uno() {
        when(delegado.getParameter("IDENTIDAD", "PERMITIR_CORREGIR_DOCUMENTO")).thenReturn(Optional.of("0"));
        assertEquals(Optional.of("0"), adapter.getParameter("IDENTIDAD", "PERMITIR_CORREGIR_DOCUMENTO"));

        when(delegado.getParameter("IDENTIDAD", "PERMITIR_CORREGIR_DOCUMENTO")).thenReturn(Optional.of("5"));
        assertEquals(Optional.of("1"), adapter.getParameter("IDENTIDAD", "PERMITIR_CORREGIR_DOCUMENTO"));
    }

    @Test
    void un_parametro_de_texto_no_se_valida_como_numero() {
        when(delegado.getParameter("RECLAMO", "ESTADO_PENDIENTE")).thenReturn(Optional.of("abc"));
        when(delegado.getParameter("X", "Y")).thenReturn(Optional.of("abc"));

        assertEquals(Optional.of("abc"), adapter.getParameter("RECLAMO", "ESTADO_PENDIENTE"));
        assertEquals(Optional.of("abc"), adapter.getParameter("X", "Y"));
        assertTrue(appender.list.isEmpty());
    }

    @Test
    void el_rango_de_los_numericos_por_defecto_esta_definido_en_un_solo_lugar() {
        assertTrue(ParametrosPorDefecto.rangoEntero(GRUPO, CLAVE).isPresent());
        assertTrue(ParametrosPorDefecto.rangoEntero("RED", "CIDRS_CAMPUS").isEmpty());
        assertTrue(ParametrosPorDefecto.rangoEntero("X", "Y").isEmpty());
        assertTrue(ParametrosPorDefecto.rangoEntero(null, "Y").isEmpty());
        ParametrosPorDefecto.todos().forEach((claveCompleta, valor) -> {
            final String[] partes = claveCompleta.split(":", 2);
            final boolean numerico = valor.matches("\\d+");
            assertEquals(numerico, ParametrosPorDefecto.rangoEntero(partes[0], partes[1]).isPresent(), claveCompleta);
            if (numerico) {
                final var rango = ParametrosPorDefecto.rangoEntero(partes[0], partes[1]).orElseThrow();
                final int porDefecto = Integer.parseInt(valor);
                assertTrue(porDefecto >= rango.minimo() && porDefecto <= rango.maximo(),
                        "el valor por defecto de " + claveCompleta + " debe estar en su propio rango");
            }
        });
    }
}
