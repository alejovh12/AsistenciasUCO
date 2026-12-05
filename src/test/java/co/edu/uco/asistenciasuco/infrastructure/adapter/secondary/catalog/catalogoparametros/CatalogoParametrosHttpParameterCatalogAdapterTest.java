package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.catalog.catalogoparametros;

import co.edu.uco.asistenciasuco.application.secondaryports.catalog.ParameterCatalogPort.ParameterCatalogException;
import co.edu.uco.asistenciasuco.application.secondaryports.catalog.ParameterCatalogPort.ParameterNotFoundException;
import co.edu.uco.asistenciasuco.infrastructure.config.properties.providers.CatalogoParametrosProviderProperties;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.net.URI;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SuppressWarnings("unchecked")
class CatalogoParametrosHttpParameterCatalogAdapterTest {

    private static final String TOKEN_M2M = "token-m2m-de-prueba";
    private static final String SECRETO = "valor-secreto-de-prueba";
    private static final String JSON = """
            {"mensajes":[],"ambiente":{"id":"aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa","nombre":"Develop"},"parametros":[
             {"parametro":{"nombre":"REGISTRO.DOMINIO_CORREO_ESTUDIANTE","activo":true},
              "metadatos":[{"metadato":{"valor":null}},{"metadato":{"valor":"uco.edu.co"}},{"metadato":{"valor":"otro"}}]},
             {"parametro":{"nombre":"asistencias.limite","activo":true},"metadatos":[{"metadato":{"valor":"20"}}]},
             {"parametro":{"nombre":"ASISTENCIAS.EXACTO","activo":true},"metadatos":[{"metadato":{"valor":"si"}}]},
             {"parametro":{"nombre":"G.INACTIVO","activo":false},"metadatos":[{"metadato":{"valor":"x"}}]},
             {"parametro":{"nombre":"G.SINMETA","activo":true},"metadatos":[]},
             {"parametro":{"nombre":"G.SOLONULO","activo":true},"metadatos":[{"metadato":{}},{"metadato":{"valor":null}}]},
             {"parametro":{"nombre":"  ","activo":true},"metadatos":[{"metadato":{"valor":"x"}}]},
             {"parametro":{"activo":true},"metadatos":[{"metadato":{"valor":"x"}}]},
             {"parametro":{"nombre":"G.SINACTIVO"},"metadatos":[{"metadato":{"valor":"presente"}}]},
             {"parametro":{"nombre":"N.ENTERO","activo":true},"metadatos":[{"metadato":{"valor":" 7 "}}]},
             {"parametro":{"nombre":"N.LARGO","activo":true},"metadatos":[{"metadato":{"valor":"9000000000"}}]},
             {"parametro":{"nombre":"N.BOOL","activo":true},"metadatos":[{"metadato":{"valor":"true"}}]},
             {"parametro":{"nombre":"N.DOBLE","activo":true},"metadatos":[{"metadato":{"valor":"2.5"}}]}
            ]}""";

    private static final String JSON_NUEVO = """
            {"parametros":[{"parametro":{"nombre":"G.SINACTIVO","activo":true},"metadatos":[{"metadato":{"valor":"nuevo"}}]},
             {"parametro":{"nombre":"N.BOOL","activo":true},"metadatos":[{"metadato":{"valor":"false"}}]}]}""";

    private final HttpClient http = mock(HttpClient.class);
    private final CatalogoParametrosTokenProvider tokens = mock(CatalogoParametrosTokenProvider.class);

    @org.junit.jupiter.api.BeforeEach
    void tokenVigente() {
        when(tokens.token()).thenReturn(TOKEN_M2M);
        when(tokens.tokenEnCache()).thenReturn(Optional.of(TOKEN_M2M));
    }

    private static CatalogoParametrosProviderProperties props(final Duration ttl) {
        return new CatalogoParametrosProviderProperties("http://localhost:8081/catalogo-parametros/api/v1/",
                URI.create("http://localhost:19090/token"), "svc-asistencias", SECRETO, null, null, Duration.ofSeconds(2), ttl, ".");
    }

    private CatalogoParametrosHttpParameterCatalogAdapter adaptor(final Duration ttl) {
        return new CatalogoParametrosHttpParameterCatalogAdapter(http, props(ttl), tokens);
    }

    /** Reloj mutable: el TTL y la gracia se prueban sin depender del tiempo real. */
    private static final class RelojMutable extends java.time.Clock {
        private java.time.Instant ahora = java.time.Instant.parse("2026-01-01T00:00:00Z");

        void avanzar(final Duration lapso) {
            ahora = ahora.plus(lapso);
        }

        @Override
        public java.time.ZoneId getZone() {
            return java.time.ZoneOffset.UTC;
        }

        @Override
        public java.time.Clock withZone(final java.time.ZoneId zone) {
            return this;
        }

        @Override
        public java.time.Instant instant() {
            return ahora;
        }
    }

    private static HttpResponse<String> respuesta(final int status, final String body) {
        final HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(status);
        when(response.body()).thenReturn(body);
        return response;
    }

    private void responde(final int status, final String body) throws Exception {
        final HttpResponse<String> response = respuesta(status, body);
        when(http.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(response);
    }

    private void respondeAsincrono(final CompletableFuture<HttpResponse<String>> futuro) {
        when(http.sendAsync(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(futuro);
    }

    @Test
    void resuelve_por_grupo_y_clave_con_el_primer_valor_no_nulo() throws Exception {
        responde(200, JSON);
        final var a = adaptor(Duration.ofMinutes(5));

        assertEquals("uco.edu.co", a.getParameter("REGISTRO", "DOMINIO_CORREO_ESTUDIANTE").orElseThrow());
        assertEquals("uco.edu.co", a.getParameter(" REGISTRO ", " DOMINIO_CORREO_ESTUDIANTE ").orElseThrow());
        assertEquals("presente", a.getParameter("G", "SINACTIVO").orElseThrow());
    }

    @Test
    void usa_la_variante_en_mayusculas_y_prefiere_la_exacta() throws Exception {
        responde(200, JSON);
        final var a = adaptor(Duration.ofMinutes(5));

        assertEquals("20", a.getParameter("asistencias", "limite").orElseThrow());
        assertEquals("si", a.getParameter("asistencias", "exacto").orElseThrow());
    }

    @Test
    void ignora_inactivos_sin_nombre_y_sin_valor() throws Exception {
        responde(200, JSON);
        final var a = adaptor(Duration.ofMinutes(5));

        assertTrue(a.getParameter("G", "INACTIVO").isEmpty());
        assertTrue(a.getParameter("G", "SINMETA").isEmpty());
        assertTrue(a.getParameter("G", "SOLONULO").isEmpty());
        assertTrue(a.getParameter("G", "AUSENTE").isEmpty());
    }

    @Test
    void argumentos_nulos_o_vacios_devuelven_vacio_sin_llamar() {
        final var a = adaptor(Duration.ofMinutes(5));

        assertTrue(a.getParameter(null, "k").isEmpty());
        assertTrue(a.getParameter("g", null).isEmpty());
        assertTrue(a.getParameter(" ", "k").isEmpty());
        assertTrue(a.getParameter("g", "").isEmpty());
        org.mockito.Mockito.verifyNoInteractions(http);
    }

    @Test
    void required_ausente_lanza_not_found() throws Exception {
        responde(200, JSON);

        final var adaptor2 = adaptor(Duration.ofMinutes(5));
        assertThrows(ParameterNotFoundException.class, () -> adaptor2.getRequiredParameter("G", "NOPE"));
    }

    @Test
    void respuesta_sin_arreglo_de_parametros_da_catalogo_vacio() throws Exception {
        responde(200, "{\"mensajes\":[]}");

        assertTrue(adaptor(Duration.ofMinutes(5)).getParameter("G", "K").isEmpty());
    }

    @Test
    void status_no_2xx_lanza_excepcion_sin_secreto() throws Exception {
        for (final int status : new int[]{401, 500, 199, 300}) {
            responde(status, "{\"detalle\":\"" + SECRETO + "\"}");
            final var adaptor2 = adaptor(Duration.ofMinutes(5));
            final var e = assertThrows(ParameterCatalogException.class, () -> adaptor2.getParameter("G", "K"));
            assertTrue(e.getMessage().contains(String.valueOf(status)));
            assertFalse(e.getMessage().contains(SECRETO));
        }
    }

    @Test
    void io_exception_se_traduce_a_excepcion_del_catalogo() throws Exception {
        when(http.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenThrow(new IOException("caida " + "red"));

        final var adaptor2 = adaptor(Duration.ofMinutes(5));
        final var e = assertThrows(ParameterCatalogException.class, () -> adaptor2.getParameter("G", "K"));
        assertFalse(e.getMessage().contains(SECRETO));
    }

    @Test
    void interrupcion_se_traduce_y_restaura_la_bandera() throws Exception {
        when(http.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenThrow(new InterruptedException());
        try {
            final var adaptor2 = adaptor(Duration.ofMinutes(5));
            assertThrows(ParameterCatalogException.class, () -> adaptor2.getParameter("G", "K"));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void json_invalido_lanza_excepcion_del_catalogo() throws Exception {
        responde(200, "{no es json");

        final var adaptor2 = adaptor(Duration.ofMinutes(5));
        assertThrows(ParameterCatalogException.class, () -> adaptor2.getParameter("G", "K"));
    }

    @Test
    void la_segunda_lectura_dentro_del_ttl_usa_la_cache() throws Exception {
        responde(200, JSON);
        final var a = adaptor(Duration.ofMinutes(5));

        a.getParameter("G", "SINACTIVO");
        a.getParameter("N", "ENTERO");

        verify(http, times(1)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
    }

    @Test
    void invalidate_all_e_invalidate_parameter_fuerzan_nueva_llamada() throws Exception {
        responde(200, JSON);
        final var a = adaptor(Duration.ofMinutes(5));

        a.getParameter("G", "SINACTIVO");
        a.invalidateAll();
        a.getParameter("G", "SINACTIVO");
        a.invalidateParameter("G", "SINACTIVO");
        a.getParameter("G", "SINACTIVO");

        verify(http, times(3)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
    }

    @Test
    void ttl_cero_consulta_en_cada_lectura() throws Exception {
        responde(200, JSON);
        final var a = adaptor(Duration.ZERO);

        a.getParameter("G", "SINACTIVO");
        a.getParameter("G", "SINACTIVO");

        verify(http, times(2)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
    }

    @Test
    void cache_vencida_se_sirve_al_instante_y_se_refresca_en_segundo_plano() throws Exception {
        responde(200, JSON);
        final var a = adaptor(Duration.ofMillis(1));
        assertEquals("presente", a.getParameter("G", "SINACTIVO").orElseThrow());
        Thread.sleep(10);
        respondeAsincrono(CompletableFuture.completedFuture(respuesta(200, JSON_NUEVO)));

        assertEquals("presente", a.getParameter("G", "SINACTIVO").orElseThrow(), "lectura vencida: valor anterior");
        assertEquals("nuevo", a.getParameter("G", "SINACTIVO").orElseThrow(), "tras el refresco: valor nuevo");
        verify(http, times(1)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
        verify(http, times(1)).sendAsync(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
    }

    @Test
    void refresco_fallido_conserva_los_valores_vencidos_sin_propagar_y_respeta_la_gracia() throws Exception {
        responde(200, JSON);
        final var reloj = new RelojMutable();
        final var a = new CatalogoParametrosHttpParameterCatalogAdapter(http, props(Duration.ofMillis(1)), tokens, reloj);
        a.getParameter("G", "SINACTIVO");
        reloj.avanzar(Duration.ofMillis(10));
        respondeAsincrono(CompletableFuture.failedFuture(new HttpTimeoutException("el catalogo tardo demasiado")));

        assertEquals("presente", a.getParameter("G", "SINACTIVO").orElseThrow());
        assertEquals("presente", a.getParameter("G", "SINACTIVO").orElseThrow());

        // Con TTL 1 ms la gracia es 1 ms: sin avanzar el reloj no se reintenta; tras avanzarlo, si.
        verify(http, times(1)).sendAsync(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
        reloj.avanzar(Duration.ofMillis(10));
        assertEquals("presente", a.getParameter("G", "SINACTIVO").orElseThrow());
        verify(http, times(2)).sendAsync(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
    }

    @Test
    void refresco_fallido_con_causa_envuelta_conserva_los_valores() throws Exception {
        responde(200, JSON);
        final var a = adaptor(Duration.ofMillis(1));
        a.getParameter("G", "SINACTIVO");
        Thread.sleep(10);
        respondeAsincrono(CompletableFuture.failedFuture(new CompletionException(new IOException("conexion rechazada"))));

        assertEquals("presente", a.getParameter("G", "SINACTIVO").orElseThrow());
        verify(http, times(1)).sendAsync(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
    }

    @Test
    void refresco_fallido_con_completion_exception_sin_causa_conserva_los_valores() throws Exception {
        responde(200, JSON);
        final var a = adaptor(Duration.ofMillis(1));
        a.getParameter("G", "SINACTIVO");
        Thread.sleep(10);
        respondeAsincrono(CompletableFuture.failedFuture(new CompletionException("sin causa", null)));

        assertEquals("presente", a.getParameter("G", "SINACTIVO").orElseThrow());
        verify(http, times(1)).sendAsync(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
    }

    @Test
    void lecturas_concurrentes_en_la_primera_carga_hacen_una_sola_peticion() throws Exception {
        final java.util.concurrent.CountDownLatch dentro = new java.util.concurrent.CountDownLatch(1);
        final java.util.concurrent.CountDownLatch soltar = new java.util.concurrent.CountDownLatch(1);
        final HttpResponse<String> response = respuesta(200, JSON);
        when(http.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenAnswer(invocation -> {
            dentro.countDown();
            soltar.await();
            return response;
        });
        final var a = adaptor(Duration.ofMinutes(5));
        final java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            final var primera = pool.submit(() -> a.getParameter("G", "SINACTIVO"));
            dentro.await();
            final java.util.concurrent.atomic.AtomicReference<Thread> segundoHilo = new java.util.concurrent.atomic.AtomicReference<>();
            final var segunda = pool.submit(() -> {
                segundoHilo.set(Thread.currentThread());
                return a.getParameter("G", "SINACTIVO");
            });
            org.awaitility.Awaitility.await().until(
                    () -> segundoHilo.get() != null && segundoHilo.get().getState() == Thread.State.WAITING);
            soltar.countDown();

            assertEquals("presente", primera.get(5, java.util.concurrent.TimeUnit.SECONDS).orElseThrow());
            assertEquals("presente", segunda.get(5, java.util.concurrent.TimeUnit.SECONDS).orElseThrow());
            verify(http, times(1)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
        } finally {
            soltar.countDown();
            pool.shutdownNow();
        }
    }

    @Test
    void refresco_con_respuesta_no_2xx_o_invalida_conserva_los_valores() throws Exception {
        responde(200, JSON);
        final var a = adaptor(Duration.ofMillis(1));
        a.getParameter("G", "SINACTIVO");
        Thread.sleep(10);
        respondeAsincrono(CompletableFuture.completedFuture(respuesta(500, "")));
        assertEquals("presente", a.getParameter("G", "SINACTIVO").orElseThrow());

        Thread.sleep(10);
        respondeAsincrono(CompletableFuture.completedFuture(respuesta(200, "{no-es-json")));
        assertEquals("presente", a.getParameter("G", "SINACTIVO").orElseThrow());

        Thread.sleep(10);
        respondeAsincrono(CompletableFuture.completedFuture(respuesta(200, JSON_NUEVO)));
        a.getParameter("G", "SINACTIVO");
        assertEquals("nuevo", a.getParameter("G", "SINACTIVO").orElseThrow());
        verify(http, times(3)).sendAsync(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
    }

    @Test
    void solo_hay_un_refresco_en_vuelo_y_las_lecturas_no_esperan() throws Exception {
        responde(200, JSON);
        final var a = adaptor(Duration.ofMillis(1));
        a.getParameter("G", "SINACTIVO");
        Thread.sleep(10);
        final CompletableFuture<HttpResponse<String>> enVuelo = new CompletableFuture<>();
        respondeAsincrono(enVuelo);

        assertEquals("presente", a.getParameter("G", "SINACTIVO").orElseThrow());
        assertEquals("true", a.getParameter("N", "BOOL").orElseThrow());
        verify(http, times(1)).sendAsync(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));

        enVuelo.complete(respuesta(200, JSON_NUEVO));
        assertEquals("nuevo", a.getParameter("G", "SINACTIVO").orElseThrow());
        assertEquals("false", a.getParameter("N", "BOOL").orElseThrow());
    }

    @Test
    void fallo_sincrono_al_lanzar_el_refresco_conserva_los_valores_y_libera_el_siguiente_intento() throws Exception {
        responde(200, JSON);
        final var a = new CatalogoParametrosHttpParameterCatalogAdapter(
                http, props(Duration.ofMillis(1)), tokens, java.time.Clock.systemUTC(), Runnable::run);
        a.getParameter("G", "SINACTIVO");
        Thread.sleep(10);
        when(http.sendAsync(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenThrow(new IllegalStateException("cliente cerrado"));

        assertEquals("presente", a.getParameter("G", "SINACTIVO").orElseThrow());
        Thread.sleep(10);
        respondeAsincrono(CompletableFuture.completedFuture(respuesta(200, JSON_NUEVO)));
        a.getParameter("G", "SINACTIVO");
        assertEquals("nuevo", a.getParameter("G", "SINACTIVO").orElseThrow());
        verify(http, times(2)).sendAsync(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
    }

    @Test
    void invalidar_con_cache_vencida_vuelve_a_cargar_de_forma_sincrona() throws Exception {
        responde(200, JSON);
        final var a = adaptor(Duration.ofMillis(1));
        a.getParameter("G", "SINACTIVO");
        Thread.sleep(10);
        a.invalidateAll();
        responde(200, JSON_NUEVO);

        assertEquals("nuevo", a.getParameter("G", "SINACTIVO").orElseThrow());
        verify(http, times(2)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
        verify(http, times(0)).sendAsync(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
    }

    @Test
    void el_refresco_en_segundo_plano_lleva_las_mismas_cabeceras_y_url() throws Exception {
        responde(200, JSON);
        final var a = adaptor(Duration.ofMillis(1));
        a.getParameter("G", "SINACTIVO");
        Thread.sleep(10);
        respondeAsincrono(CompletableFuture.completedFuture(respuesta(200, JSON)));
        a.getParameter("G", "SINACTIVO");

        final ArgumentCaptor<HttpRequest> captor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(http).sendAsync(captor.capture(), any(HttpResponse.BodyHandler.class));
        final HttpRequest request = captor.getValue();
        assertEquals("Bearer " + TOKEN_M2M, request.headers().firstValue("Authorization").orElseThrow());
        assertEquals("application/json", request.headers().firstValue("Accept").orElseThrow());
        assertEquals("GET", request.method());
        assertEquals("http://localhost:8081/catalogo-parametros/api/v1/parametros/consulta/m2m",
                request.uri().toString());
        assertEquals(Duration.ofSeconds(2), request.timeout().orElseThrow());
    }

    @Test
    void la_gracia_maxima_tras_fallo_es_de_treinta_segundos() {
        assertEquals(Duration.ofSeconds(30), CatalogoParametrosHttpParameterCatalogAdapter.GRACIA_MAXIMA_TRAS_FALLO);
    }

    @Test
    void la_peticion_lleva_el_bearer_m2m_accept_y_la_url_de_consulta_m2m() throws Exception {
        responde(200, JSON);
        adaptor(Duration.ofMinutes(5)).getParameter("G", "SINACTIVO");

        final ArgumentCaptor<HttpRequest> captor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(http).send(captor.capture(), any(HttpResponse.BodyHandler.class));
        final HttpRequest request = captor.getValue();
        assertEquals("Bearer " + TOKEN_M2M, request.headers().firstValue("Authorization").orElseThrow());
        assertEquals("application/json", request.headers().firstValue("Accept").orElseThrow());
        assertEquals("GET", request.method());
        assertEquals("http://localhost:8081/catalogo-parametros/api/v1/parametros/consulta/m2m",
                request.uri().toString());
        assertEquals(Duration.ofSeconds(2), request.timeout().orElseThrow());
    }

    @Test
    void get_parameter_as_convierte_los_tipos_soportados() throws Exception {
        responde(200, JSON);
        final var a = adaptor(Duration.ofMinutes(5));

        assertEquals("presente", a.getParameterAs("G", "SINACTIVO", String.class));
        assertEquals(7, a.getParameterAs("N", "ENTERO", Integer.class));
        assertEquals(7, a.getParameterAs("N", "ENTERO", int.class));
        assertEquals(9000000000L, a.getParameterAs("N", "LARGO", Long.class));
        assertEquals(9000000000L, a.getParameterAs("N", "LARGO", long.class));
        assertEquals(true, a.getParameterAs("N", "BOOL", Boolean.class));
        assertEquals(true, a.getParameterAs("N", "BOOL", boolean.class));
        assertEquals(2.5, a.getParameterAs("N", "DOBLE", Double.class));
        assertEquals(2.5, a.getParameterAs("N", "DOBLE", double.class));
        assertThrows(IllegalArgumentException.class, () -> a.getParameterAs("N", "ENTERO", java.math.BigDecimal.class));
        assertThrows(ParameterNotFoundException.class, () -> a.getParameterAs("N", "NOPE", Integer.class));
    }

    @Test
    void primera_carga_fallida_no_reintenta_durante_la_gracia() throws Exception {
        when(http.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenThrow(new HttpTimeoutException("el catalogo tardo demasiado"));
        final var a = adaptor(Duration.ofMinutes(5));

        assertThrows(ParameterCatalogException.class, () -> a.getParameter("G", "SINACTIVO"));
        final var e = assertThrows(ParameterCatalogException.class, () -> a.getParameter("G", "SINACTIVO"));
        assertThrows(ParameterCatalogException.class, () -> a.getParameter("N", "ENTERO"));

        // Gracia = min(TTL 5 min, 30 s): las lecturas siguientes fallan al instante sin volver a llamar al Catalogo.
        verify(http, times(1)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
        assertFalse(e.getMessage().contains(SECRETO));
    }

    @Test
    void primera_carga_con_respuesta_no_2xx_tambien_activa_la_gracia() throws Exception {
        responde(503, "{}");
        final var a = adaptor(Duration.ofMinutes(5));

        assertThrows(ParameterCatalogException.class, () -> a.getParameter("G", "SINACTIVO"));
        assertThrows(ParameterCatalogException.class, () -> a.getParameter("G", "SINACTIVO"));

        verify(http, times(1)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
    }

    @Test
    void primera_carga_fallida_reintenta_pasada_la_gracia() throws Exception {
        final HttpResponse<String> ok = respuesta(200, JSON);
        when(http.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenThrow(new IOException("conexion rechazada"))
                .thenReturn(ok);
        final var a = adaptor(Duration.ofMillis(1));

        assertThrows(ParameterCatalogException.class, () -> a.getParameter("G", "SINACTIVO"));
        Thread.sleep(10);

        // Con TTL 1 ms la gracia es 1 ms: pasada la gracia la lectura vuelve a cargar de forma sincrona.
        assertEquals("presente", a.getParameter("G", "SINACTIVO").orElseThrow());
        verify(http, times(2)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
    }

    @Test
    void ttl_cero_sin_gracia_reintenta_en_cada_lectura_tras_un_fallo() throws Exception {
        when(http.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenThrow(new IOException("conexion rechazada"));
        final var a = adaptor(Duration.ZERO);

        assertThrows(ParameterCatalogException.class, () -> a.getParameter("G", "SINACTIVO"));
        assertThrows(ParameterCatalogException.class, () -> a.getParameter("G", "SINACTIVO"));

        verify(http, times(2)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
    }

    @Test
    void lecturas_concurrentes_con_la_primera_carga_fallida_hacen_una_sola_peticion() throws Exception {
        final java.util.concurrent.CountDownLatch dentro = new java.util.concurrent.CountDownLatch(1);
        final java.util.concurrent.CountDownLatch soltar = new java.util.concurrent.CountDownLatch(1);
        when(http.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenAnswer(invocation -> {
            dentro.countDown();
            soltar.await();
            throw new HttpTimeoutException("el catalogo tardo demasiado");
        });
        final var a = adaptor(Duration.ofMinutes(5));
        final java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            final var primera = pool.submit(() -> a.getParameter("G", "SINACTIVO"));
            dentro.await();
            final java.util.concurrent.atomic.AtomicReference<Thread> segundoHilo = new java.util.concurrent.atomic.AtomicReference<>();
            final var segunda = pool.submit(() -> {
                segundoHilo.set(Thread.currentThread());
                return a.getParameter("G", "SINACTIVO");
            });
            org.awaitility.Awaitility.await().until(
                    () -> segundoHilo.get() != null && segundoHilo.get().getState() == Thread.State.WAITING);
            soltar.countDown();

            final var e1 = assertThrows(java.util.concurrent.ExecutionException.class,
                    () -> primera.get(5, java.util.concurrent.TimeUnit.SECONDS));
            final var e2 = assertThrows(java.util.concurrent.ExecutionException.class,
                    () -> segunda.get(5, java.util.concurrent.TimeUnit.SECONDS));
            assertTrue(e1.getCause() instanceof ParameterCatalogException);
            assertTrue(e2.getCause() instanceof ParameterCatalogException);
            // El segundo lector no repite la peticion que acaba de fallar: falla al instante dentro de la gracia.
            verify(http, times(1)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
        } finally {
            soltar.countDown();
            pool.shutdownNow();
        }
    }

    @Test
    void un_401_descarta_el_token_y_reintenta_una_vez_con_el_nuevo() throws Exception {
        final HttpResponse<String> noAutorizado = respuesta(401, "{}");
        final HttpResponse<String> ok = respuesta(200, JSON);
        when(http.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(noAutorizado).thenReturn(ok);

        assertEquals("presente", adaptor(Duration.ofMinutes(5)).getParameter("G", "SINACTIVO").orElseThrow());

        verify(tokens).invalidar();
        verify(http, times(2)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
    }

    @Test
    void sin_token_en_cache_el_refresco_pide_el_token_en_otro_hilo_y_envia() throws Exception {
        responde(200, JSON);
        final var a = adaptor(Duration.ofMillis(1));
        a.getParameter("G", "SINACTIVO");
        Thread.sleep(10);
        when(tokens.tokenEnCache()).thenReturn(Optional.empty());
        respondeAsincrono(CompletableFuture.completedFuture(respuesta(200, JSON_NUEVO)));

        assertEquals("presente", a.getParameter("G", "SINACTIVO").orElseThrow());
        org.awaitility.Awaitility.await().untilAsserted(
                () -> assertEquals("nuevo", a.getParameter("G", "SINACTIVO").orElseThrow()));
        // Con TTL de 1 ms cada lectura posterior vuelve a vencer la cache: basta comprobar que el refresco pidio el token.
        verify(tokens, org.mockito.Mockito.atLeast(2)).token();
    }

    @Test
    void sin_token_en_cache_y_keycloak_caido_el_refresco_conserva_los_valores() throws Exception {
        responde(200, JSON);
        final var a = adaptor(Duration.ofMillis(1));
        a.getParameter("G", "SINACTIVO");
        Thread.sleep(10);
        when(tokens.tokenEnCache()).thenReturn(Optional.empty());
        when(tokens.token()).thenThrow(new ParameterCatalogException("keycloak caido"));

        assertEquals("presente", a.getParameter("G", "SINACTIVO").orElseThrow());
        Thread.sleep(50);
        assertEquals("presente", a.getParameter("G", "SINACTIVO").orElseThrow());
        verify(http, times(0)).sendAsync(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
    }

    @Test
    void no_sirve_el_valor_que_la_bd_rechazo_y_sirve_el_ultimo_valido() throws Exception {
        responde(200, JSON);
        final var a = adaptor(Duration.ofMinutes(5));
        assertEquals("20", a.getParameter("asistencias", "limite").orElseThrow());

        a.retenerValorValido("asistencias", "limite", "20", "15");

        assertEquals("15", a.getParameter("asistencias", "limite").orElseThrow());
        // sobrevive a la invalidacion: la cache recargada vuelve a traer el mismo valor rechazado
        a.invalidateAll();
        assertEquals("15", a.getParameter("asistencias", "limite").orElseThrow());
        assertEquals("15", a.getRequiredParameter("asistencias", "limite"));
        // no afecta a otros parametros
        assertEquals("si", a.getParameter("asistencias", "exacto").orElseThrow());
    }

    @Test
    void sin_valor_valido_retenido_la_lectura_queda_vacia_para_que_aplique_el_valor_por_defecto() throws Exception {
        responde(200, JSON);
        final var a = adaptor(Duration.ofMinutes(5));

        a.retenerValorValido("asistencias", "limite", "20", null);

        assertTrue(a.getParameter("asistencias", "limite").isEmpty());
    }

    @Test
    void un_valor_nuevo_del_catalogo_distinto_del_rechazado_se_sirve_y_liberar_retoma_el_catalogo() throws Exception {
        responde(200, JSON);
        final var a = adaptor(Duration.ofMinutes(5));
        a.retenerValorValido("asistencias", "limite", "otro-valor", "15");
        assertEquals("20", a.getParameter("asistencias", "limite").orElseThrow());

        a.retenerValorValido("asistencias", "limite", "20", "15");
        assertEquals("15", a.getParameter("asistencias", "limite").orElseThrow());
        a.liberar(" asistencias ", " limite ");
        assertEquals("20", a.getParameter("asistencias", "limite").orElseThrow());
    }
}
