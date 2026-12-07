package co.edu.uco.asistenciasuco.infrastructure.config.security;

import jakarta.servlet.DispatcherType;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.security.jwt.InstitutionalJwtAuthenticationConverter;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.security.jwt.contract.JwtClaimsExtractor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

/**
 * Configuración de seguridad HTTP, deliberadamente neutral respecto al proveedor de identidad:
 * no importa nada de {@code keycloak} ni conoce cómo un proveedor concreto estructura sus
 * claims. Depende únicamente de {@link JwtDecoder} y {@link JwtClaimsExtractor}, ambos
 * registrados por el Composition Root de seguridad según
 * {@code app.adapters.security.provider} (legacy o Security Baseline).
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {
    private static final String RUTA_SESIONES = "/api/v1/sesiones/**";
    private static final String RUTA_GRUPOS = "/api/v1/grupos/**";

    private static final String ROLE_ADMINISTRADOR = "ADMINISTRADOR";
    private static final String ROLE_DECANO = "DECANO";
    private static final String ROLE_COORDINADOR = "COORDINADOR";
    private static final String ROLE_DOCENTE = "DOCENTE";
    private static final String ROLE_ESTUDIANTE = "ESTUDIANTE";

    @Value("${app.security.cors.allowed-origins:http://localhost:4200}")
    private String allowedOrigins;

    @Value("${app.security.azure-events.webhook-token:}")
    private String azureWebhookToken;

    /** CF-05: HSTS (solo en HTTPS) activo por defecto; se apaga con APP_SECURITY_HSTS_ENABLED=false. */
    @Value("${app.security.headers.hsts-enabled:true}")
    private boolean hstsEnabled;

    @Bean
    public InstitutionalJwtAuthenticationConverter institutionalJwtAuthenticationConverter(
            final JwtClaimsExtractor jwtClaimsExtractor
    ) {
        return new InstitutionalJwtAuthenticationConverter(jwtClaimsExtractor);
    }

    @Bean
    @SuppressWarnings("java:S4502")
    public SecurityFilterChain securityFilterChain(
            final HttpSecurity http,
            final JwtDecoder jwtDecoder,
            final InstitutionalJwtAuthenticationConverter institutionalJwtAuthenticationConverter,
            final AuthenticationEntryPoint authenticationEntryPoint,
            final AccessDeniedHandler accessDeniedHandler,
            final ObjectProvider<SecurityPepEnforcementFilter> securityPepEnforcementFilter,
            final ObjectProvider<org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping> requestMappingHandlerMappings,
            final ObjectProvider<co.edu.uco.asistenciasuco.infrastructure.adapter.primary.security.handler.SecurityErrorResponseWriter> errorResponseWriter
    ) throws Exception {
        http
            .cors(Customizer.withDefaults())
            // Política CSRF explícita (Sonar java:S4502, hotspot revisado como Safe):
            // /api/v1/** es una API REST stateless. La API de negocio se autentica solo con un JWT
            // en Authorization: Bearer (credencial explícita que el navegador NO adjunta solo, a
            // diferencia de una cookie) y el webhook /api/v1/internal/azure-events, con el header
            // aeg-sas-token validado por AzureEventGridAuthFilter (fail-closed). Ninguna ruta
            // /api/v1/** autentica por cookie ni HttpSession (SessionCreationPolicy.STATELESS), así
            // que no hay credencial ambiente que un sitio ajeno pueda hacer valer y el token CSRF
            // no protege nada. Además, una petición insegura sin Bearer debe llegar al mecanismo de
            // autenticación y responder 401, no 403 de CSRF.
            // REVISAR ESTA DECISIÓN antes de introducir autenticación por cookie, BFF con cookie
            // HttpOnly o sesión de navegador hacia ESTA API: CSRF deberá volver a habilitarse para ese flujo.
            // El modo baseline no lo hace: la SPA obtiene el Bearer del realm central con PKCE y la cookie BFF
            // solo existe entre el navegador y el PDP.
            // Fuera de /api/v1/** la protección CSRF de Spring Security sigue activa.
            // /api/v2/sesiones/** (MAINT-003F) es la misma API REST stateless Bearer-only: aplica
            // exactamente la misma justificación y se excluye con el mismo alcance acotado.
            .csrf(csrf -> csrf.ignoringRequestMatchers("/api/v1/**", "/api/v2/sesiones/**"))
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            // CF-05: CSP, X-Frame-Options DENY, HSTS condicionado, nosniff, Referrer-Policy y Permissions-Policy explicitos.
            .headers(headers -> SecurityHttpHeaders.apply(headers, hstsEnabled))
            .addFilterBefore(
                    new AzureEventGridAuthFilter(azureWebhookToken),
                    org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter.class
            );

        http
            .exceptionHandling(exceptionHandling -> exceptionHandling
                .authenticationEntryPoint(authenticationEntryPoint)
                .accessDeniedHandler(accessDeniedHandler)
            )
            .authorizeHttpRequests(auth -> auth
                // CULM-001 A.2-5: un error lanzado en un filtro se despacha a /error; ese despacho muestra el estado real (y el
                // PEP ya exime /error, SecurityPublicEndpoints.ERROR_VIEW) en vez de un 401 falso por no estar autenticado.
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                // F-EST-S14: solo el preflight CORS de las dos rutas publicas de matricula QR admite OPTIONS sin token.
                .requestMatchers(HttpMethod.OPTIONS, SecurityPublicEndpoints.MATRICULA_QR_VALIDAR, SecurityPublicEndpoints.MATRICULA_QR_REGISTRO).permitAll()
                .requestMatchers(SecurityPublicEndpoints.ACTUATOR).permitAll()
                // permitAll de AUTORIZACION: la autenticacion la exige AzureEventGridAuthFilter (header
                // aeg-sas-token, fail-closed). No equivale a un endpoint sin autenticacion.
                .requestMatchers(AzureEventGridAuthFilter.WEBHOOK_PATH).permitAll()
                // IDENT-001: verificacion publica del correo. permitAll solo para esta ruta POST (sin comodin /public/**): la
                // credencial es el token de un solo uso y el limite de intentos lo aplica VerificacionCorreoRateLimitFilter.
                .requestMatchers(HttpMethod.POST, SecurityPublicEndpoints.VERIFICAR_CORREO).permitAll()
                // H-27: estado del enlace (sin consumirlo), misma credencial y mismo limite de intentos por IP.
                .requestMatchers(HttpMethod.POST, SecurityPublicEndpoints.VERIFICAR_CORREO_ESTADO).permitAll()
                // HU176B: matricula publica por QR/PIN. Las unicas dos rutas publicas de negocio nuevas, declaradas una por una
                // (sin comodin /public/**): la credencial es el token/PIN rotativo; el limite de intentos lo aplica
                // MatriculaQrRateLimitFilter y la red del campus y el interruptor los exige el caso de uso.
                .requestMatchers(HttpMethod.POST, SecurityPublicEndpoints.MATRICULA_QR_VALIDAR, SecurityPublicEndpoints.MATRICULA_QR_REGISTRO).permitAll()
                // INT-003 (MessageUcoLab 0.3.0, paso 12): textos de la interfaz (tambien en el login). Solo GET y su preflight,
                // un segmento ({codigo}); el caso de uso solo responde codigos UI### y MensajesInterfazRateLimitFilter limita por IP.
                .requestMatchers(HttpMethod.GET, SecurityPublicEndpoints.MENSAJES_INTERFAZ).permitAll()
                .requestMatchers(HttpMethod.OPTIONS, SecurityPublicEndpoints.MENSAJES_INTERFAZ).permitAll()
                // Solo lectura de documentación runtime. La propiedad de Swagger UI controla
                // si estos handlers existen; ningún endpoint de negocio se abre por esta regla.
                .requestMatchers(
                        HttpMethod.GET,
                        "/swagger-ui",
                        "/swagger-ui/**",
                        "/openapi/openapi-golden-path.yaml"
                ).permitAll()
                // Catálogo institucional de solo lectura: áreas de conocimiento (sedes retiradas: HU020/HU140 descartadas)
                .requestMatchers(HttpMethod.GET, "/api/v1/admin/areas", "/api/v1/admin/areas/**")
                    .hasAnyRole(ROLE_ADMINISTRADOR, ROLE_DECANO, ROLE_COORDINADOR)
                .requestMatchers("/api/v1/admin/**").hasRole(ROLE_ADMINISTRADOR)
                // CULM-001 A.2-3 (F-TRX-018, DEC-022 §2): el ADMINISTRADOR no opera las vistas de decano ni de coordinador.
                .requestMatchers("/api/v1/decano/**").hasRole(ROLE_DECANO)
                // Unica excepcion: el catalogo de periodos lo consume la pantalla del administrador (admin-periodos, admin-system),
                // tambien en su version paginada (PAG-SERVIDOR lote 4).
                .requestMatchers(HttpMethod.GET, "/api/v1/coordinador/periodos-academicos", "/api/v1/coordinador/periodos-academicos/paginados")
                    .hasAnyRole(ROLE_DECANO, ROLE_COORDINADOR, ROLE_ADMINISTRADOR)
                // CULM-001 B2NM: asociar es una operacion del coordinador; el decano solo consulta la malla.
                .requestMatchers(HttpMethod.GET, "/api/v1/coordinador/planes-estudio/*/asignaturas-asociables").hasRole(ROLE_COORDINADOR)
                .requestMatchers(HttpMethod.GET, "/api/v1/coordinador/planes-estudio", "/api/v1/coordinador/planes-estudio/**", "/api/v1/coordinador/periodos-academicos/**", "/api/v1/coordinador/asignaturas", "/api/v1/coordinador/asignaturas/**")
                    .hasAnyRole(ROLE_DECANO, ROLE_COORDINADOR)
                .requestMatchers("/api/v1/coordinador/**").hasRole(ROLE_COORDINADOR)
                .requestMatchers("/api/v1/docente/**").hasRole(ROLE_DOCENTE)
                // CIERRE-W1B: el directorio general /api/v1/docentes/** se retiro (sin usuario ejecutor ni ambito).
                // Los directorios con ambito son /admin/docentes, /decano/docentes y /coordinador/docentes.
                .requestMatchers("/api/v1/estudiante/**").hasRole(ROLE_ESTUDIANTE)
                // IDENT-001: dominio institucional vigente para validar el formulario de registro manual del estudiante.
                // DEC-073: tambien lo leen ADMINISTRADOR (alta de decanos) y DECANO (alta de coordinadores); solo expone el dominio.
                .requestMatchers(HttpMethod.GET, "/api/v1/configuracion/registro-estudiante")
                    .hasAnyRole(ROLE_DOCENTE, ROLE_COORDINADOR, ROLE_DECANO, ROLE_ADMINISTRADOR)
                // Directorio de estudiantes (golden path 1.2.0, DEC-027/DEC-032): DOCENTE, COORDINADOR y ADMINISTRADOR; el ambito
                // (grupos propios, programas, institucion) lo aplica usp_consultar_directorio_estudiantes_paginado.
                .requestMatchers("/api/v1/estudiantes/**").hasAnyRole(ROLE_DOCENTE, ROLE_COORDINADOR, ROLE_ADMINISTRADOR)
                // VAL ROL-05 (2026-11-12): POST /api/v1/usuarios (alta sin ejecutor ni ambito) se retiro; el alta de usuarios va
                // solo por los flujos con ambito (decanos, coordinadores, docentes del programa, admision de estudiantes).
                // Estado de acceso y reconciliacion de cuentas: administrador, decano y coordinador; el alcance (facultad /
                // programa) y los roles gestionables se validan en Application (AccesoCuentaService).
                .requestMatchers(HttpMethod.POST, "/api/v1/identidad/cuentas/acceso/*")
                    .hasAnyRole(ROLE_ADMINISTRADOR, ROLE_DECANO, ROLE_COORDINADOR)
                // IDENT-002: reenvio del enlace de activacion; el alcance se valida en Application y la cuenta pendiente
                // y la espera minima en la base de datos.
                .requestMatchers(HttpMethod.POST, "/api/v1/identidad/cuentas/activacion/reenvios")
                    .hasAnyRole(ROLE_ADMINISTRADOR, ROLE_DECANO, ROLE_COORDINADOR)
                .requestMatchers(HttpMethod.POST, RUTA_SESIONES).hasRole(ROLE_DOCENTE)
                .requestMatchers(HttpMethod.PUT, RUTA_SESIONES).hasRole(ROLE_DOCENTE)
                .requestMatchers(HttpMethod.PATCH, RUTA_SESIONES).hasRole(ROLE_DOCENTE)
                // CULM-001 B.2: tomas de asistencia de la sesion (POST cubierto por /api/v1/sesiones/**) y operaciones sobre
                // una toma (cierre, lote, consultas, QR). Titularidad en Application y en la DB.
                .requestMatchers(HttpMethod.GET, "/api/v1/sesiones/*/tomas").hasRole(ROLE_DOCENTE)
                .requestMatchers(HttpMethod.GET, "/api/v1/sesiones/*/tomas/resumen").hasRole(ROLE_DOCENTE)
                // PAG-SERVIDOR lote 6: resumen de la sesion y detalle de la sesion paginados en la DB (docente titular).
                .requestMatchers(HttpMethod.GET, "/api/v1/sesiones/*/tomas/resumen/paginado").hasRole(ROLE_DOCENTE)
                .requestMatchers(HttpMethod.GET, "/api/v1/sesiones/*/registros/paginados").hasRole(ROLE_DOCENTE)
                .requestMatchers("/api/v1/tomas/**").hasRole(ROLE_DOCENTE)
                // Sesiones agrupadas por grupo: usadas por el docente para elegir la sesion sobre
                // la que va a tomar asistencia. La titularidad sobre el grupo se valida en
                // Application via InstitutionalScopePort (ver ConsultarSesionesPorGrupoUseCaseImpl).
                .requestMatchers(HttpMethod.GET, "/api/v1/sesiones/grupo/*").hasRole(ROLE_DOCENTE)
                // Contrato UTC v2 de sesiones (UTC-D05/D08): escrituras y lecturas solo DOCENTE; la
                // titularidad sobre grupo/sesion se valida en Application (InstitutionalScopePort) y,
                // en escrituras, tambien en la DB (usp_*_sesion_v2).
                .requestMatchers("/api/v2/sesiones/**").hasRole(ROLE_DOCENTE)
                .requestMatchers(HttpMethod.POST, "/api/v1/asistencias/lote").hasRole(ROLE_DOCENTE)
                .requestMatchers(HttpMethod.POST, "/api/v1/asistencias/revisiones").hasRole(ROLE_ESTUDIANTE)
                // CULM-001 D.2 (CONTRACT D 3.3): configuracion del formulario de reclamos (tope de soportes, tamano y tipos de archivo, limite
                // de subidas, dias del plazo). El estudiante la usa para armar el formulario y el docente ve los mismos limites; la DB valida el rol.
                .requestMatchers(HttpMethod.GET, "/api/v1/configuracion/reclamos").hasAnyRole(ROLE_ESTUDIANTE, ROLE_DOCENTE)
                // Subida de soportes de revision: unicamente el estudiante propietario sube en su
                // propio nombre (OWNERSHIP_DECISION.md: DOCENTE upload = OUT_OF_SCOPE, sin
                // capability). La descarga GET /api/v1/archivos/{fileId} queda en la regla
                // catch-all authenticated() de abajo: el ownership real (404 para no-propietario,
                // incluido cualquier rol) se resuelve en Application, no aqui.
                .requestMatchers(HttpMethod.POST, "/api/v1/archivos/subir").hasRole(ROLE_ESTUDIANTE)
                // Consulta de asistencias por grupo (ruta legacy vía POST): mismo criterio que
                // GET /api/v1/grupos/{grupoId}/asistencias.
                .requestMatchers(HttpMethod.POST, "/api/v1/asistencias/consultas/grupo")
                    .hasAnyRole(ROLE_DOCENTE, ROLE_COORDINADOR, ROLE_ADMINISTRADOR)
                // Listado institucional completo de grupos: NO es la fuente de "mis grupos" del
                // docente (esa es GET /api/v1/docente/horarios, ya scopeada por Usuario->Docente).
                // Abrir este listado a DOCENTE permitiria enumerar grupos de otros docentes.
                .requestMatchers(HttpMethod.GET, "/api/v1/grupos")
                    .hasAnyRole(ROLE_COORDINADOR, ROLE_ADMINISTRADOR)
                // CULM-001 A.2-15 (DEC-027): busqueda por documento exacto del estudiante a matricular, solo del DOCENTE
                // titular (la titularidad la valida usp_buscar_estudiante_por_documento_grupo, SEC_002). Va ANTES de
                // GET /api/v1/grupos/** para no abrirla a COORDINADOR ni ADMINISTRADOR.
                .requestMatchers(HttpMethod.GET, "/api/v1/grupos/*/estudiantes/busqueda").hasRole(ROLE_DOCENTE)
                // Sub-recursos de un grupo especifico (estudiantes, asistencias): el DOCENTE si
                // los necesita, pero scopeados a su propio grupo en Application via
                // InstitutionalScopePort (ver ConsultarEstudiantesGrupoUseCaseImpl /
                // ConsultarAsistenciasPorGrupoUseCaseImpl).
                // CULM-001 B2NM (S3 minimo): programas de un grupo para el selector de matricula; el ambito lo valida el SP.
                .requestMatchers(HttpMethod.GET, "/api/v1/grupos/*/programas")
                    .hasAnyRole(ROLE_DOCENTE, ROLE_COORDINADOR, ROLE_DECANO)
                .requestMatchers(HttpMethod.GET, RUTA_GRUPOS)
                    .hasAnyRole(ROLE_DOCENTE, ROLE_COORDINADOR, ROLE_ADMINISTRADOR)
                // F-COO-004 (CULM-001 A): matricula solo del DOCENTE titular (la DB valida titularidad, SEC_002).
                // COORDINADOR y ADMINISTRADOR no matriculan (usp_registrar_estudiante_en_grupo exige perfil DOCENTE).
                .requestMatchers(HttpMethod.POST, "/api/v1/grupos/*/estudiantes", "/api/v1/grupos/{grupoId}/estudiantes")
                    .hasRole(ROLE_DOCENTE)
                // IDENT-001: reenvio del enlace de verificacion de correo. Mismo criterio que la matricula manual: la DB valida
                // que el ejecutor sea docente titular del grupo o coordinador de su programa.
                // HU176B: el docente abre (POST), regenera (POST /rotacion) y cierra (DELETE) la ventana de matricula por QR de su
                // grupo. La titularidad se valida en Application y en la DB. Va ANTES de los comodines de /grupos/**.
                .requestMatchers(HttpMethod.POST, "/api/v1/grupos/*/matricula-qr", "/api/v1/grupos/*/matricula-qr/rotacion").hasRole(ROLE_DOCENTE)
                .requestMatchers(HttpMethod.DELETE, "/api/v1/grupos/*/matricula-qr").hasRole(ROLE_DOCENTE)
                .requestMatchers(HttpMethod.POST, "/api/v1/grupos/*/estudiantes/*/reenviar-verificacion")
                    .hasAnyRole(ROLE_DOCENTE, ROLE_COORDINADOR)
                // DEC-065 (4): solo el COORDINADOR crea grupos (usp_crear_grupo exige ese perfil); el docente y el administrador
                // reciben 403. Retira la excepcion F3 del docente.
                .requestMatchers(HttpMethod.POST, "/api/v1/grupos").hasRole(ROLE_COORDINADOR)
                .requestMatchers(HttpMethod.POST, RUTA_GRUPOS).hasAnyRole(ROLE_COORDINADOR, ROLE_ADMINISTRADOR)
                // SES-GEN-01 (DR-05): solo el COORDINADOR edita grupos (usp_actualizar_grupo exige ese perfil y su ambito); el administrador recibe 403.
                .requestMatchers(HttpMethod.PUT, RUTA_GRUPOS).hasRole(ROLE_COORDINADOR)
                .requestMatchers(HttpMethod.DELETE, RUTA_GRUPOS).hasAnyRole(ROLE_COORDINADOR, ROLE_ADMINISTRADOR)
                // Utilidad de desarrollo para forzar eventos SSE manualmente: no tiene todavía
                // un rol funcional propio; se restringe a ADMINISTRADOR hasta que Realtime
                // tenga su propio Port (ver documentación).
                .requestMatchers(HttpMethod.POST, "/api/v1/realtime/emit").hasRole(ROLE_ADMINISTRADOR)
                // CULM-001 D.9-c (F-TRX-016): el diagnostico del canal tambien es solo del ADMINISTRADOR.
                .requestMatchers(HttpMethod.GET, "/api/v1/realtime/status").hasRole(ROLE_ADMINISTRADOR)
                .requestMatchers("/api/v1/realtime/**").authenticated()
                .requestMatchers("/api/v1/**").authenticated()
                .anyRequest().authenticated()
            )
            .oauth2ResourceServer(oauth2 -> oauth2
                .authenticationEntryPoint(authenticationEntryPoint)
                .accessDeniedHandler(accessDeniedHandler)
                .jwt(jwt -> jwt
                    .decoder(jwtDecoder)
                    .jwtAuthenticationConverter(institutionalJwtAuthenticationConverter)
                )
            );

        // SEC-BASELINE-001: unico punto de registro del filtro PEP (su FilterRegistrationBean servlet
        // esta deshabilitado). Despues de autenticar el Bearer y antes de AuthorizationFilter.
        // CULM-001 D.9-a (F-EST-024, OBS-17): en modo baseline, una ruta sin handler responde 404 sin consultar al PDP; ese filtro se
        // registra justo ANTES del PEP (ambos despues de BearerTokenAuthenticationFilter, en orden de registro).
        securityPepEnforcementFilter.ifAvailable(filter -> {
            if (errorResponseWriter.getIfAvailable() != null) {
                http.addFilterAfter(
                        new UnmappedRouteFilter(requestMappingHandlerMappings, errorResponseWriter.getObject()),
                        org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter.class
                );
            }
            http.addFilterAfter(
                    filter,
                    org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter.class
            );
        });

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        final CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isBlank())
                .toList());
        configuration.setAllowedMethods(List.of(
                HttpMethod.GET.name(),
                HttpMethod.POST.name(),
                HttpMethod.PUT.name(),
                HttpMethod.PATCH.name(),
                HttpMethod.DELETE.name(),
                HttpMethod.OPTIONS.name()
        ));
        configuration.setAllowedHeaders(List.of(
                HttpHeaders.AUTHORIZATION,
                HttpHeaders.CONTENT_TYPE,
                "X-Correlation-Id",
                HttpHeaders.ACCEPT
        ));
        configuration.setExposedHeaders(List.of("X-Correlation-Id", "X-Decision-Id"));
        // Bearer-only en ambos modos: ninguna cookie (ni la del BFF del baseline) es credencial de esta API.
        configuration.setAllowCredentials(false);
        configuration.setMaxAge(3600L);

        final UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

}
