package co.edu.uco.notificaciones.infrastructure.web;

import co.edu.uco.notificaciones.infrastructure.config.NotificacionesAuthProperties;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.jwt.JwtException;
import tools.jackson.databind.json.JsonMapper;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TD-124: autenticacion OAuth2 client-credentials del servicio, con un emisor OIDC local que firma tokens reales. */
class BearerJwtFilterTest {

    private final JsonMapper json = JsonMapper.builder().build();
    private HttpServer emisor;
    private String issuer;
    private RSAKey clave;

    @BeforeEach
    void iniciarEmisor() throws Exception {
        clave = new RSAKeyGenerator(2048).keyID("k1").generate();
        emisor = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        issuer = "http://127.0.0.1:" + emisor.getAddress().getPort() + "/realms/uco";
        emisor.createContext("/realms/uco/.well-known/openid-configuration", e -> responder(e,
                "{\"issuer\":\"" + issuer + "\",\"jwks_uri\":\"" + issuer + "/jwks\"}"));
        emisor.createContext("/realms/uco/jwks", e -> responder(e, new JWKSet(clave.toPublicJWK()).toString()));
        emisor.start();
    }

    @AfterEach
    void detener() {
        emisor.stop(0);
        MDC.clear();
    }

    private static void responder(final com.sun.net.httpserver.HttpExchange e, final String cuerpo) throws java.io.IOException {
        final byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
        e.getResponseHeaders().add("Content-Type", "application/json");
        e.sendResponseHeaders(200, bytes.length);
        e.getResponseBody().write(bytes);
        e.close();
    }

    private String token(final String emisorToken, final String audiencia, final long venceEnMs, final RSAKey firma) throws Exception {
        final JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder().issuer(emisorToken).subject("asistencias-backend")
                .issueTime(new Date()).expirationTime(new Date(System.currentTimeMillis() + venceEnMs));
        if (audiencia != null) {
            claims.audience(audiencia);
        }
        final SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(firma.getKeyID())
                .type(JOSEObjectType.JWT).build(), claims.build());
        jwt.sign(new RSASSASigner(firma));
        return jwt.serialize();
    }

    private BearerJwtFilter filtro(final String audiencia) {
        return new BearerJwtFilter(new NotificacionesAuthProperties("oauth2", issuer, audiencia), json);
    }

    private MockHttpServletResponse invocar(final BearerJwtFilter filtro, final String ruta, final String autorizacion,
                                            final MockFilterChain cadena) throws Exception {
        final MockHttpServletRequest peticion = new MockHttpServletRequest("GET", ruta);
        peticion.setRequestURI(ruta);
        if (autorizacion != null) {
            peticion.addHeader("Authorization", autorizacion);
        }
        final MockHttpServletResponse respuesta = new MockHttpServletResponse();
        filtro.doFilter(peticion, respuesta, cadena);
        return respuesta;
    }

    @Test
    void unTokenValidoDelEmisorContinua() throws Exception {
        final MockFilterChain cadena = new MockFilterChain();
        final MockHttpServletResponse r = invocar(filtro(""), "/api/v1/notificaciones",
                "Bearer " + token(issuer, null, 60_000, clave), cadena);
        assertEquals(200, r.getStatus());
        assertNotNull(cadena.getRequest());
    }

    @Test
    void sinTokenOConEsquemaIncorrectoResponde401ConCuerpoUniforme() throws Exception {
        MDC.put(CorrelationFilter.MDC_CLAVE, "corr-7");
        for (final String autorizacion : new String[]{null, "", "Basic abc", "Bearer ", "Bearer basura"}) {
            final MockFilterChain cadena = new MockFilterChain();
            final MockHttpServletResponse r = invocar(filtro(""), "/api/v1/notificaciones", autorizacion, cadena);
            assertEquals(401, r.getStatus(), String.valueOf(autorizacion));
            assertNull(cadena.getRequest());
            assertEquals("Bearer", r.getHeader("WWW-Authenticate"));
            final var cuerpo = json.readTree(r.getContentAsString());
            assertEquals("NO_AUTORIZADO", cuerpo.get("code").asString());
            assertEquals("corr-7", cuerpo.get("correlationId").asString());
        }
    }

    @Test
    void tokenVencidoDeOtroEmisorOFirmadoConOtraClaveSeRechaza() throws Exception {
        final RSAKey ajena = new RSAKeyGenerator(2048).keyID("k1").generate();
        final String[] invalidos = {
                token(issuer, null, -120_000, clave),
                token("http://otro-emisor/realms/x", null, 60_000, clave),
                token(issuer, null, 60_000, ajena)
        };
        for (final String invalido : invalidos) {
            final MockFilterChain cadena = new MockFilterChain();
            assertEquals(401, invocar(filtro(""), "/api/v1/notificaciones", "Bearer " + invalido, cadena).getStatus());
            assertNull(cadena.getRequest());
        }
    }

    @Test
    void conAudienciaConfiguradaExigeQueElTokenLaTraiga() throws Exception {
        final BearerJwtFilter filtro = filtro("notificaciones-uco");
        assertEquals(200, invocar(filtro, "/api/v1/x", "Bearer " + token(issuer, "notificaciones-uco", 60_000, clave),
                new MockFilterChain()).getStatus());
        assertEquals(401, invocar(filtro, "/api/v1/x", "Bearer " + token(issuer, "otra-api", 60_000, clave),
                new MockFilterChain()).getStatus());
        assertEquals(401, invocar(filtro, "/api/v1/x", "Bearer " + token(issuer, null, 60_000, clave),
                new MockFilterChain()).getStatus());
    }

    @Test
    void lasSondasDeSaludSonAbiertasPeroPrometheusNo() throws Exception {
        final BearerJwtFilter filtro = filtro("");
        for (final String ruta : new String[]{"/actuator/health", "/actuator/health/readiness", "/actuator/info"}) {
            final MockFilterChain cadena = new MockFilterChain();
            assertEquals(200, invocar(filtro, ruta, null, cadena).getStatus());
            assertNotNull(cadena.getRequest(), ruta);
        }
        assertEquals(401, invocar(filtro, "/actuator/prometheus", null, new MockFilterChain()).getStatus());
    }

    @Test
    void elDecodificadorRechazaUnTokenMalFormado() {
        final var decoder = BearerJwtFilter.decodificador(new NotificacionesAuthProperties("oauth2", issuer, ""));
        assertThrows(JwtException.class, () -> decoder.decode("no-es-un-jwt"));
    }

    @Test
    void laConfiguracionValidaElModoYElEmisor() {
        assertEquals("api-key", new NotificacionesAuthProperties(null, null, null).modo());
        assertEquals("api-key", new NotificacionesAuthProperties(" ", "", "").modo());
        assertEquals("oauth2", new NotificacionesAuthProperties(" OAuth2 ", "https://emisor", " aud ").modo());
        assertEquals("aud", new NotificacionesAuthProperties("oauth2", "https://emisor", " aud ").audience());
        assertThrows(IllegalArgumentException.class, () -> new NotificacionesAuthProperties("basic", "", ""));
        assertThrows(IllegalArgumentException.class, () -> new NotificacionesAuthProperties("oauth2", " ", ""));
        assertTrue(new NotificacionesAuthProperties("api-key", null, null).issuerUri().isEmpty());
    }
}
