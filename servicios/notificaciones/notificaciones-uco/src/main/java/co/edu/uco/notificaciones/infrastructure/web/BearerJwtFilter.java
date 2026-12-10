package co.edu.uco.notificaciones.infrastructure.web;

import co.edu.uco.notificaciones.infrastructure.adapter.in.rest.dto.ErrorResponse;
import co.edu.uco.notificaciones.infrastructure.config.NotificacionesAuthProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * TD-124: con {@code notificaciones.auth.modo=oauth2} exige {@code Authorization: Bearer <jwt>} en todo salvo las sondas de salud
 * (igual que {@link ApiKeyFilter}). El JWT (client-credentials del backend) se valida contra el emisor configurado: firma con
 * las claves publicas del emisor, emisor, vigencia y, si se configura, audiencia. No usa la cadena de filtros de Spring Security.
 */
@Component
@ConditionalOnProperty(prefix = "notificaciones.auth", name = "modo", havingValue = "oauth2")
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class BearerJwtFilter extends OncePerRequestFilter {

    private static final Logger LOGGER = LoggerFactory.getLogger(BearerJwtFilter.class);
    private static final String PREFIJO = "Bearer ";

    private final JwtDecoder decoder;
    private final JsonMapper json;

    public BearerJwtFilter(final NotificacionesAuthProperties propiedades, final JsonMapper json) {
        this(decodificador(propiedades), json);
    }

    BearerJwtFilter(final JwtDecoder decoder, final JsonMapper json) {
        this.decoder = decoder;
        this.json = json;
    }

    static JwtDecoder decodificador(final NotificacionesAuthProperties propiedades) {
        // Las claves se descubren de forma perezosa (primera peticion): el servicio arranca aunque el emisor aun no responda.
        final NimbusJwtDecoder nimbus = NimbusJwtDecoder.withIssuerLocation(propiedades.issuerUri()).build();
        final OAuth2TokenValidator<Jwt> base = JwtValidators.createDefaultWithIssuer(propiedades.issuerUri());
        if (propiedades.audience().isEmpty()) {
            nimbus.setJwtValidator(base);
        } else {
            final String audiencia = propiedades.audience();
            final OAuth2TokenValidator<Jwt> audienciaValida = jwt -> jwt.getAudience() != null && jwt.getAudience().contains(audiencia)
                    ? OAuth2TokenValidatorResult.success()
                    : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "La audiencia del token no es valida.", null));
            nimbus.setJwtValidator(new DelegatingOAuth2TokenValidator<>(base, audienciaValida));
        }
        return nimbus;
    }

    @Override
    protected boolean shouldNotFilter(final HttpServletRequest request) {
        final String ruta = request.getRequestURI();
        return ruta.equals("/actuator/health") || ruta.startsWith("/actuator/health/") || ruta.equals("/actuator/info");
    }

    @Override
    protected void doFilterInternal(final HttpServletRequest request, final HttpServletResponse response, final FilterChain chain)
            throws ServletException, IOException {
        final String cabecera = request.getHeader("Authorization");
        if (cabecera != null && cabecera.startsWith(PREFIJO)) {
            try {
                decoder.decode(cabecera.substring(PREFIJO.length()).strip());
                chain.doFilter(request, response);
                return;
            } catch (final JwtException excepcion) {
                LOGGER.warn("Peticion rechazada por token invalido: metodo={}, ruta={}, causa={}", request.getMethod(),
                        request.getRequestURI(), excepcion.getClass().getSimpleName());
            }
        } else {
            LOGGER.warn("Peticion rechazada por Authorization Bearer ausente: metodo={}, ruta={}", request.getMethod(),
                    request.getRequestURI());
        }
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setHeader("WWW-Authenticate", "Bearer");
        response.setContentType("application/json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(json.writeValueAsString(new ErrorResponse("NO_AUTORIZADO",
                "Falta el token Bearer o no es valido.", MDC.get(CorrelationFilter.MDC_CLAVE))));
    }
}
