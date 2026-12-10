package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.error;

import co.edu.uco.asistenciasuco.application.exception.ApplicationException;
import co.edu.uco.asistenciasuco.application.exception.business.TooManyRequestsException;
import co.edu.uco.asistenciasuco.application.features.catalogo.resolvermensajeusuario.primaryports.ResolverMensajeUsuarioInputPort;
import co.edu.uco.asistenciasuco.crosscutting.exception.TechnicalException;
import co.edu.uco.asistenciasuco.crosscutting.util.TextHelper;
import co.edu.uco.asistenciasuco.crosscutting.sanitization.SensitiveDataSanitizer;
import co.edu.uco.asistenciasuco.crosscutting.validation.ValidationIssue;
import co.edu.uco.asistenciasuco.infrastructure.audit.web.AuditRequestAttributes;
import co.edu.uco.asistenciasuco.infrastructure.observability.correlation.CorrelationIdContext;
import co.edu.uco.asistenciasuco.infrastructure.failure.DatabaseUnavailableDetector;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@RestControllerAdvice
public final class GlobalExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    static final String RETRY_AFTER_SEGUNDOS = "60";

    private final ResolverMensajeUsuarioInputPort resolverMensajeUsuario;

    public GlobalExceptionHandler(final ResolverMensajeUsuarioInputPort resolverMensajeUsuario) {
        this.resolverMensajeUsuario = Objects.requireNonNull(resolverMensajeUsuario, "El puerto ResolverMensajeUsuarioInputPort es obligatorio.");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleUnreadableMessage(
            final HttpMessageNotReadableException exception,
            final HttpServletRequest request
    ) {
        final ApiErrorDescriptor descriptor = ApiErrorCatalog.invalidRequest();
        final Optional<ResolvedInputError> resolvedError = JacksonInputErrorResolver.resolve(exception);
        logFrameworkBadRequest(descriptor, request, resolvedError.map(ResolvedInputError::field).stream().toList());
        return resolvedError
                .map(error -> buildResponse(descriptor, request, List.of(toFieldError(error))))
                .orElseGet(() -> buildResponse(descriptor, request));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleMethodArgumentTypeMismatch(
            final MethodArgumentTypeMismatchException exception,
            final HttpServletRequest request
    ) {
        final ApiErrorDescriptor descriptor = ApiErrorCatalog.invalidRequest();
        logFrameworkBadRequest(descriptor, request, List.of(exception.getName()));
        return buildResponse(descriptor, request, resolveTypeMismatchFieldError(exception.getName(), exception.getRequiredType()));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiErrorResponse> handleMissingRequestParameter(
            final MissingServletRequestParameterException exception,
            final HttpServletRequest request
    ) {
        final ApiErrorDescriptor descriptor = ApiErrorCatalog.requestValidationError();
        final String field = exception.getParameterName();
        logFrameworkBadRequest(descriptor, request, List.of(field));
        return buildResponse(descriptor, request, List.of(new ApiFieldError(
                field,
                ApiFieldErrorCode.FIELD_REQUIRED.name(),
                "El parametro '" + field + "' es obligatorio."
        )));
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ApiErrorResponse> handleMissingRequestPart(
            final MissingServletRequestPartException exception,
            final HttpServletRequest request
    ) {
        final ApiErrorDescriptor descriptor = ApiErrorCatalog.requestValidationError();
        final String field = exception.getRequestPartName();
        logFrameworkBadRequest(descriptor, request, List.of(field));
        return buildResponse(descriptor, request, List.of(new ApiFieldError(
                field,
                ApiFieldErrorCode.FIELD_REQUIRED.name(),
                "El campo multipart '" + field + "' es obligatorio."
        )));
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiErrorResponse> handleUnsupportedMediaType(
            final HttpMediaTypeNotSupportedException exception,
            final HttpServletRequest request
    ) {
        final ApiErrorDescriptor descriptor = ApiErrorCatalog.unsupportedMediaType();
        logFrameworkBadRequest(descriptor, request);
        return buildResponse(descriptor, request);
    }

    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public ResponseEntity<ApiErrorResponse> handleNotAcceptable(
            final HttpMediaTypeNotAcceptableException exception,
            final HttpServletRequest request
    ) {
        final ApiErrorDescriptor descriptor = ApiErrorCatalog.notAcceptable();
        logFrameworkBadRequest(descriptor, request);
        return buildResponse(descriptor, request);
    }

    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<ApiErrorResponse> handleMalformedMultipart(
            final MultipartException exception,
            final HttpServletRequest request
    ) {
        final ApiErrorDescriptor descriptor = ApiErrorCatalog.malformedMultipart();
        logFrameworkBadRequest(descriptor, request);
        return buildResponse(descriptor, request);
    }

    /**
     * ROL-06: Bean Validation (primera barrera, {@code @Valid} en el {@code @RequestBody}) responde con el MISMO contrato que
     * los validators propios: 400 {@code VALIDATION_ERROR} con {@code details[]} de {@code field/code/message}. Los mensajes
     * por defecto del proveedor de validacion nunca se exponen.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleBeanValidation(
            final MethodArgumentNotValidException exception,
            final HttpServletRequest request
    ) {
        final ApiErrorDescriptor descriptor = ApiErrorCatalog.requestValidationError();
        final List<ApiFieldError> details = BeanValidationFieldErrorMapper.from(exception.getBindingResult());
        logFrameworkBadRequest(descriptor, request,
                details.stream().map(ApiFieldError::field).distinct().sorted().toList());
        return buildResponse(descriptor, request, details);
    }

    @ExceptionHandler({
            TypeMismatchException.class,
            HandlerMethodValidationException.class,
            BindException.class
    })
    public ResponseEntity<ApiErrorResponse> handleFrameworkBadRequest(
            final Exception exception,
            final HttpServletRequest request
    ) {
        final ApiErrorDescriptor descriptor = ApiErrorCatalog.invalidRequest();
        logFrameworkBadRequest(descriptor, request);
        return buildResponse(descriptor, request);
    }

    @ExceptionHandler(RequestValidationException.class)
    public ResponseEntity<ApiErrorResponse> handleRequestValidation(
            final RequestValidationException exception,
            final HttpServletRequest request
    ) {
        final ApiErrorDescriptor descriptor = exception.getErrorCode() == null
                ? ApiErrorCatalog.requestValidationError()
                : ApiErrorCatalog.validationWithCode(exception.getErrorCode());
        logRequestValidation(descriptor, exception, request);
        return buildResponse(
                descriptor,
                request,
                exception.getValidationResult().issues().stream().map(ApiFieldErrorMapper::from).toList()
        );
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiErrorResponse> handleMethodNotSupported(
            final HttpRequestMethodNotSupportedException exception,
            final HttpServletRequest request
    ) {
        final ApiErrorDescriptor descriptor = ApiErrorCatalog.methodNotAllowed();
        logFrameworkBadRequest(descriptor, request);
        final ResponseEntity<ApiErrorResponse> response = buildResponse(descriptor, request);
        if (exception.getSupportedHttpMethods() == null || exception.getSupportedHttpMethods().isEmpty()) {
            return response;
        }
        return ResponseEntity.status(response.getStatusCode())
                .headers(response.getHeaders())
                .allow(exception.getSupportedHttpMethods().toArray(new HttpMethod[0]))
                .body(response.getBody());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiErrorResponse> handleMaxUploadSizeExceeded(
            final MaxUploadSizeExceededException exception,
            final HttpServletRequest request
    ) {
        final ApiErrorDescriptor descriptor = ApiErrorCatalog.uploadSizeExceeded();
        logFrameworkBadRequest(descriptor, request);
        return buildResponse(descriptor, request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNoResourceFound(
            final NoResourceFoundException exception,
            final HttpServletRequest request
    ) {
        final ApiErrorDescriptor descriptor = ApiErrorCatalog.resourceNotFound();
        logFrameworkNotFound(descriptor, request);
        return buildResponse(descriptor, request);
    }

    @ExceptionHandler(ApplicationException.class)
    public ResponseEntity<ApiErrorResponse> handleApplication(
            final ApplicationException exception,
            final HttpServletRequest request
    ) {
        final ApiErrorDescriptor descriptor = ApiErrorCatalog.fromApplicationException(exception);
        if (descriptor.status() == HttpStatus.INTERNAL_SERVER_ERROR && DatabaseUnavailableDetector.isConnectionFailure(exception)) {
            return databaseUnavailable(exception, request);
        }
        if (descriptor.status().is5xxServerError()) {
            logInternal(descriptor, exception, request);
        } else {
            logControlled(descriptor, request);
        }
        final ResponseEntity<ApiErrorResponse> respuesta = buildResponse(descriptor, request);
        if (descriptor.status() == HttpStatus.TOO_MANY_REQUESTS) {
            // CULM-001 B.2 (3.2.7): un limite de intentos del caso de uso indica cuando reintentar (ventana de un minuto);
            // E2E-C (H-41): un bloqueo con espera exacta la informa.
            final String espera = exception instanceof TooManyRequestsException limite && limite.retryAfterSegundos() > 0
                    ? String.valueOf(limite.retryAfterSegundos())
                    : RETRY_AFTER_SEGUNDOS;
            return ResponseEntity.status(respuesta.getStatusCode()).headers(respuesta.getHeaders())
                    .header(HttpHeaders.RETRY_AFTER, espera).body(respuesta.getBody());
        }
        if (descriptor.status() == HttpStatus.SERVICE_UNAVAILABLE) {
            // TD-007: interbloqueo o lock timeout de la BD (503 reintentable) informan cuando reintentar, como la BD no disponible.
            return ResponseEntity.status(respuesta.getStatusCode()).headers(respuesta.getHeaders())
                    .header(HttpHeaders.RETRY_AFTER, RETRY_AFTER_SEGUNDOS).body(respuesta.getBody());
        }
        return respuesta;
    }

    @ExceptionHandler(TechnicalException.class)
    public ResponseEntity<ApiErrorResponse> handleTechnical(
            final TechnicalException exception,
            final HttpServletRequest request
    ) {
        if (DatabaseUnavailableDetector.isConnectionFailure(exception)) {
            return databaseUnavailable(exception, request);
        }
        final ApiErrorDescriptor descriptor = ApiErrorCatalog.fromTechnicalException(exception);
        logInternal(descriptor, exception, request);
        return buildResponse(descriptor, request);
    }

    /**
     * E2E P3 (Ola 3 «para revisar»): el cliente cerro la conexion (un {@code EventSource} abortado, una pestaña cerrada) mientras el
     * servidor aun escribia. No es un fallo del servidor: la respuesta ya no es utilizable y escribir un cuerpo de error sobre
     * {@code text/event-stream} lanzaba «No converter ... text/event-stream» y dejaba un ERROR 500 en el log. Se ignora sin cuerpo.
     */
    @ExceptionHandler(AsyncRequestNotUsableException.class)
    public void handleClienteDesconectado(final AsyncRequestNotUsableException exception, final HttpServletRequest request) {
        LOGGER.debug("Cliente desconectado durante una respuesta asincrona. path={}, causa={}", safePath(request),
                exception.getClass().getSimpleName());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleUnexpected(
            final Exception exception,
            final HttpServletRequest request
    ) {
        if (DatabaseUnavailableDetector.isConnectionFailure(exception)) {
            return databaseUnavailable(exception, request);
        }
        final ApiErrorDescriptor descriptor = ApiErrorCatalog.internalError();
        logInternal(descriptor, exception, request);
        return buildResponse(descriptor, request);
    }

    /**
     * REA-02 (revision final P3): SQL Server sin conexion responde 503 {@code ERR_BD_NO_DISPONIBLE} con {@code Retry-After}, no un
     * 500 generico. Se registra una sola linea WARN con la clase de la causa y el correlationId, sin la traza, para no inundar el
     * log mientras dura la caida (cada peticion repite el mismo fallo). El texto del catalogo (que vive en la propia BD) puede no
     * resolverse: se usa el respaldo del enum.
     */
    private ResponseEntity<ApiErrorResponse> databaseUnavailable(final Exception exception, final HttpServletRequest request) {
        final ApiErrorDescriptor descriptor = ApiErrorCatalog.databaseUnavailable();
        final Throwable causa = DatabaseUnavailableDetector.find(exception);
        LOGGER.warn(
                "Base de datos no disponible. status={}, code={}, path={}, correlationId={}, causa={}",
                descriptor.status().value(),
                descriptor.code(),
                safePath(request),
                CorrelationIdContext.getAsString(),
                (causa == null ? exception : causa).getClass().getName()
        );
        final ResponseEntity<ApiErrorResponse> respuesta = buildResponse(descriptor, request);
        return ResponseEntity.status(respuesta.getStatusCode()).headers(respuesta.getHeaders())
                .header(HttpHeaders.RETRY_AFTER, RETRY_AFTER_SEGUNDOS).body(respuesta.getBody());
    }

    private ResponseEntity<ApiErrorResponse> buildResponse(final ApiErrorDescriptor descriptor, final HttpServletRequest request) {
        return buildResponse(descriptor, request, List.of());
    }

    /**
     * El contrato de error es siempre {@code ApiErrorResponse} en JSON. El Content-Type se fija
     * explicitamente para que Spring no negocie contra el {@code Accept} del cliente: un
     * EventSource envia solo {@code text/event-stream} y, sin esto, el error del canal SSE
     * terminaria en {@code HttpMediaTypeNotAcceptableException} (500 o 400 sin cuerpo).
     */
    private ResponseEntity<ApiErrorResponse> buildResponse(
            final ApiErrorDescriptor descriptor,
            final HttpServletRequest request,
            final List<ApiFieldError> details
    ) {
        AuditRequestAttributes.storeErrorCode(request, descriptor.code());
        final String resolvedMessage = resolveErrorMessage(descriptor);
        return ResponseEntity.status(descriptor.status()).contentType(MediaType.APPLICATION_JSON).body(new ApiErrorResponse(
                OffsetDateTime.now(ZoneId.systemDefault()),
                descriptor.status().value(),
                descriptor.status().getReasonPhrase(),
                descriptor.code(),
                resolvedMessage,
                safePath(request),
                CorrelationIdContext.getAsString(),
                details == null ? List.of() : details
        ));
    }

    private String resolveErrorMessage(final ApiErrorDescriptor descriptor) {
        try {
            // VAL-oleada3 MSG-05: el texto se busca por el codigo de mensaje de la definicion (por defecto el mismo codigo de la
            // respuesta) y sus marcadores se llenan con los argumentos de la excepcion.
            final Optional<String> catalogMessage = resolverMensajeUsuario.execute(descriptor.messageCode())
                    .map(texto -> TextHelper.reemplazarMarcadores(texto, descriptor.messageArgs().toArray()));
            // Un texto del catalogo con el marcador de parametro sin resolver ("{}") nunca se muestra: se prefiere el mensaje de la
            // excepcion, que ya trae el parametro (por ejemplo el dominio institucional de VCE_001).
            if (catalogMessage.isPresent() && !TextHelper.isNullOrBlank(catalogMessage.get())
                    && !(catalogMessage.get().contains("{}") && !TextHelper.isNullOrBlank(descriptor.message()))) {
                return catalogMessage.get();
            }
        } catch (final RuntimeException _) {
            LOGGER.debug("No se pudo resolver mensaje de usuario para codigo: {}", descriptor.code());
        }
        return TextHelper.isNullOrBlank(descriptor.message()) ? descriptor.status().getReasonPhrase() : descriptor.message();
    }

    private void logControlled(
            final ApiErrorDescriptor descriptor,
            final HttpServletRequest request
    ) {
        LOGGER.warn(
                "Handled application exception. status={}, code={}, path={}, correlationId={}",
                descriptor.status().value(),
                descriptor.code(),
                safePath(request),
                CorrelationIdContext.getAsString()
        );
    }

    private void logRequestValidation(
            final ApiErrorDescriptor descriptor,
            final RequestValidationException exception,
            final HttpServletRequest request
    ) {
        final List<String> validationFields = exception.getValidationResult()
                .issues()
                .stream()
                .map(ValidationIssue::field)
                .distinct()
                .sorted()
                .toList();
        LOGGER.warn(
                "Handled request validation. status={}, code={}, path={}, correlationId={}, validationFields={}",
                descriptor.status().value(),
                descriptor.code(),
                safePath(request),
                CorrelationIdContext.getAsString(),
                validationFields
        );
    }

    private void logFrameworkBadRequest(
            final ApiErrorDescriptor descriptor,
            final HttpServletRequest request
    ) {
        logFrameworkBadRequest(descriptor, request, List.of());
    }

    private void logFrameworkBadRequest(
            final ApiErrorDescriptor descriptor,
            final HttpServletRequest request,
            final List<String> validationFields
    ) {
        if (validationFields != null && !validationFields.isEmpty()) {
            LOGGER.warn(
                    "Handled invalid request. status={}, code={}, path={}, correlationId={}, validationFields={}",
                    descriptor.status().value(),
                    descriptor.code(),
                    safePath(request),
                    CorrelationIdContext.getAsString(),
                    validationFields
            );
            return;
        }
        LOGGER.warn(
                "Handled invalid request. status={}, code={}, path={}, correlationId={}",
                descriptor.status().value(),
                descriptor.code(),
                safePath(request),
                CorrelationIdContext.getAsString()
        );
    }

    private List<ApiFieldError> resolveTypeMismatchFieldError(final String field, final Class<?> requiredType) {
        if (requiredType == null) {
            return List.of();
        }
        if (UUID.class.equals(requiredType)) {
            return List.of(new ApiFieldError(
                    field,
                    ApiFieldErrorCode.FIELD_INVALID_UUID.name(),
                    "El identificador '" + field + "' debe tener un formato UUID valido."
            ));
        }
        if (Integer.class.equals(requiredType) || int.class.equals(requiredType)
                || Long.class.equals(requiredType) || long.class.equals(requiredType)) {
            return List.of(new ApiFieldError(
                    field,
                    ApiFieldErrorCode.FIELD_INVALID_TYPE.name(),
                    "El campo '" + field + "' debe contener un valor numerico valido."
            ));
        }
        if (Boolean.class.equals(requiredType) || boolean.class.equals(requiredType)) {
            return List.of(new ApiFieldError(
                    field,
                    ApiFieldErrorCode.FIELD_INVALID_TYPE.name(),
                    "El campo '" + field + "' debe contener true o false."
            ));
        }
        return List.of();
    }

    private ApiFieldError toFieldError(final ResolvedInputError error) {
        return new ApiFieldError(error.field(), error.code().name(), error.message());
    }

    private void logFrameworkNotFound(
            final ApiErrorDescriptor descriptor,
            final HttpServletRequest request
    ) {
        LOGGER.warn(
                "Handled resource not found. status={}, code={}, path={}, correlationId={}",
                descriptor.status().value(),
                descriptor.code(),
                safePath(request),
                CorrelationIdContext.getAsString()
        );
    }

    private void logInternal(
            final ApiErrorDescriptor descriptor,
            final Exception exception,
            final HttpServletRequest request
    ) {
        LOGGER.error(
                "Handled internal exception. status={}, code={}, path={}, correlationId={}",
                descriptor.status().value(),
                descriptor.code(),
                safePath(request),
                CorrelationIdContext.getAsString(),
                sanitizedCopy(exception)
        );
    }

    private String safePath(final HttpServletRequest request) {
        return SensitiveDataSanitizer.sanitizeForLog(request.getRequestURI(), 240);
    }

    /**
     * La traza viaja como throwable (ultimo argumento del logger) para que el encoder JSON la emita como {@code stack_trace}
     * estructurado y no incrustada en el mensaje. Se copia con el mensaje saneado (sin credenciales ni datos sensibles) y la
     * misma pila.
     */
    static Throwable sanitizedCopy(final Throwable original) {
        return sanitizedCopy(original, java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>()));
    }

    /** Las causas ciclicas se cortan al volver a un throwable ya copiado. */
    private static Throwable sanitizedCopy(final Throwable original, final java.util.Set<Throwable> vistos) {
        vistos.add(original);
        final Throwable causa = original.getCause();
        final SanitizedThrowable copy = new SanitizedThrowable(original,
                causa == null || vistos.contains(causa) ? null : sanitizedCopy(causa, vistos));
        copy.setStackTrace(original.getStackTrace());
        return copy;
    }

    /** Copia saneada de una excepcion: conserva el tipo original en el texto y la pila. */
    static final class SanitizedThrowable extends RuntimeException {
        private static final long serialVersionUID = 1L;

        SanitizedThrowable(final Throwable original, final Throwable cause) {
            super(original.getClass().getName() + ": "
                    + SensitiveDataSanitizer.sanitizeForLog(original.getMessage(), 2_000), cause, true, true);
        }
    }
}
