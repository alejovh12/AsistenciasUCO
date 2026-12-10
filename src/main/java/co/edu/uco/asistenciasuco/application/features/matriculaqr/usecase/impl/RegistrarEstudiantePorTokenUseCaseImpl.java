package co.edu.uco.asistenciasuco.application.features.matriculaqr.usecase.impl;

import co.edu.uco.asistenciasuco.application.exception.catalog.MensajeUsuarioErrorCode;
import co.edu.uco.asistenciasuco.application.exception.internal.InternalApplicationException;
import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import co.edu.uco.asistenciasuco.application.features.matriculaqr.MatriculaQrAccesoPolicy;
import co.edu.uco.asistenciasuco.application.features.matriculaqr.usecase.RegistrarEstudiantePorTokenUseCase;
import co.edu.uco.asistenciasuco.application.features.usuario.correoinstitucional.CorreoInstitucionalPolicy;
import co.edu.uco.asistenciasuco.application.features.usuario.domain.rules.PasswordRegistroRule;
import co.edu.uco.asistenciasuco.application.secondaryports.identity.IdentityProviderPort;
import co.edu.uco.asistenciasuco.application.secondaryports.identity.dto.CrearCuentaIdentidadDTO;
import co.edu.uco.asistenciasuco.application.secondaryports.notification.Notificacion;
import co.edu.uco.asistenciasuco.application.secondaryports.notification.NotificacionPort;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimeEvent;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimePublisherPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.MatriculaQrRepositoryPort;
import co.edu.uco.asistenciasuco.application.security.InstitutionalRole;
import co.edu.uco.asistenciasuco.application.features.identidad.sincronizarcuenta.DesfaseIdentidadRegistrador;
import co.edu.uco.asistenciasuco.application.secondaryports.identity.UsuarioSincronizacionIdentidadPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * HU176B (CA-03): alta publica y matricula. Flujo DB-first como HU050: el command de base de datos debe terminar bien
 * antes de crear la cuenta en el proveedor de identidad, y un fallo del IdP nunca deshace la base de datos (deuda TD-015,
 * se resuelve con IAM-001). No hay contrasena por defecto: la elige el estudiante.
 *
 * <p>E2E-C (H-40, anti-enumeracion): la respuesta es la misma, con el mismo codigo HTTP y el mismo cuerpo, exista o no una cuenta
 * con el documento o el correo enviados. Si la cuenta existe, la base de datos no escribe nada y devuelve al titular; el aviso real
 * ("ya tienes una cuenta, asi entras o recuperas tu clave") sale solo al correo que el titular tiene registrado (la cola resuelve el
 * correo por idUsuario), nunca al que se escribio en el formulario, y no lleva datos del solicitante. Si el documento existe con otro
 * correo, el aviso va al correo del titular del documento; si solo existe el correo, a su titular. Un conflicto del proveedor de
 * identidad tras guardar en la base de datos tambien responde igual (sin aviso: no hay un titular al que escribir) y se registra.</p>
 */
public final class RegistrarEstudiantePorTokenUseCaseImpl implements RegistrarEstudiantePorTokenUseCase {

    public static final String EVENTO_MATRICULADO = MatricularEstudianteAutenticadoUseCaseImpl.EVENTO_MATRICULADO;
    static final String PLATAFORMA_SIN_ENLACE = "la plataforma de asistencia";
    private static final Logger LOGGER = LoggerFactory.getLogger(RegistrarEstudiantePorTokenUseCaseImpl.class);

    private final MatriculaQrAccesoPolicy acceso;
    private final CorreoInstitucionalPolicy correoPolicy;
    private final MatriculaQrRepositoryPort repositorio;
    private final IdentityProviderPort identityProvider;
    private final NotificacionPort notificacionPort;
    private final RealtimePublisherPort realtime;
    private final String urlPlataforma;
    private final UsuarioSincronizacionIdentidadPort desfases;

    /** Sin URL de la plataforma: el aviso de cuenta existente nombra la plataforma sin enlace. */
    public RegistrarEstudiantePorTokenUseCaseImpl(
            final MatriculaQrAccesoPolicy acceso,
            final CorreoInstitucionalPolicy correoPolicy,
            final MatriculaQrRepositoryPort repositorio,
            final IdentityProviderPort identityProvider,
            final NotificacionPort notificacionPort,
            final RealtimePublisherPort realtime
    ) {
        this(acceso, correoPolicy, repositorio, identityProvider, notificacionPort, realtime, "");
    }

    public RegistrarEstudiantePorTokenUseCaseImpl(
            final MatriculaQrAccesoPolicy acceso,
            final CorreoInstitucionalPolicy correoPolicy,
            final MatriculaQrRepositoryPort repositorio,
            final IdentityProviderPort identityProvider,
            final NotificacionPort notificacionPort,
            final RealtimePublisherPort realtime,
            final String urlPlataforma
    ) {
        this(acceso, correoPolicy, repositorio, identityProvider, notificacionPort, realtime, urlPlataforma, null);
    }

    public RegistrarEstudiantePorTokenUseCaseImpl(
            final MatriculaQrAccesoPolicy acceso,
            final CorreoInstitucionalPolicy correoPolicy,
            final MatriculaQrRepositoryPort repositorio,
            final IdentityProviderPort identityProvider,
            final NotificacionPort notificacionPort,
            final RealtimePublisherPort realtime,
            final String urlPlataforma,
            final UsuarioSincronizacionIdentidadPort desfases
    ) {
        this.acceso = Objects.requireNonNull(acceso, "MatriculaQrAccesoPolicy es obligatoria.");
        this.correoPolicy = Objects.requireNonNull(correoPolicy, "CorreoInstitucionalPolicy es obligatoria.");
        this.repositorio = Objects.requireNonNull(repositorio, "MatriculaQrRepositoryPort es obligatorio.");
        this.identityProvider = Objects.requireNonNull(identityProvider, "IdentityProviderPort es obligatorio.");
        this.notificacionPort = Objects.requireNonNull(notificacionPort, "NotificacionPort es obligatorio.");
        this.realtime = Objects.requireNonNull(realtime, "RealtimePublisherPort es obligatorio.");
        this.urlPlataforma = urlPlataforma == null ? "" : urlPlataforma.strip();
        this.desfases = desfases;
    }

    @Override
    public Resultado execute(final Comando comando) {
        Objects.requireNonNull(comando, "El comando para registrar al estudiante es obligatorio.");
        acceso.exigirHabilitada();
        acceso.exigirRedCampus(comando.direccionIp());
        ValidarTokenMatriculaUseCaseImpl.exigirUnaSolaCredencial(comando.token(), comando.pin());
        exigirDatos(comando);
        // V2B-211: la misma politica de clave del resto del sistema, antes de tocar la DB o el IdP.
        PasswordRegistroRule.resolver(comando.password(), comando.numeroIdentificacion());
        // IDENT-001: se rechaza antes de tocar la DB o el IdP; el SP repite la regla como autoridad final.
        correoPolicy.exigir(comando.correo());

        final MatriculaQrRepositoryPort.MatriculaRealizada matricula = repositorio.registrarPublico(
                new MatriculaQrRepositoryPort.RegistroPublico(
                        new MatriculaQrRepositoryPort.CredencialMatricula(comando.token(), comando.pin()),
                        comando.tipoIdentificacionId(), comando.numeroIdentificacion(),
                        comando.primerNombre(), vacioSiNulo(comando.segundoNombre()),
                        comando.primerApellido(), vacioSiNulo(comando.segundoApellido()),
                        comando.correo(), comando.programaId()));

        final Resultado resultado = new Resultado(matricula.idGrupo(), String.valueOf(comando.numeroIdentificacion()));
        if (matricula.cuentaExistente()) {
            // H-40: nada se escribio; se responde igual que un alta nueva y se avisa al titular de la cuenta.
            avisarCuentaExistente(matricula);
            return resultado;
        }

        // DB SUCCESS a partir de aqui: el IdP nunca se invoca antes.
        final boolean cuentaCreada = provisionarIdentidad(comando, matricula);
        if (cuentaCreada) {
            avisarVerificacionCorreo(comando, matricula);
        }
        realtime.publish(RealtimeEvent.of(EVENTO_MATRICULADO, Map.of("grupo", matricula.idGrupo().toString(), "origen", "QR")));
        return resultado;
    }

    /**
     * {@code false} si el proveedor de identidad ya tenia una cuenta con ese usuario (H-40: no se revela con un 409; se registra y se
     * responde igual que un alta nueva, sin aviso de verificacion porque ese correo no recibio una cuenta).
     */
    private boolean provisionarIdentidad(final Comando comando, final MatriculaQrRepositoryPort.MatriculaRealizada matricula) {
        if (matricula == null || matricula.idUsuario() == null) {
            throw new InternalApplicationException(
                    "No fue posible resolver la identidad institucional del usuario despues de la matricula por QR.");
        }
        try {
            identityProvider.crearCuenta(new CrearCuentaIdentidadDTO(
                    String.valueOf(comando.numeroIdentificacion()),
                    matricula.idUsuario(),
                    comando.correo().strip().toLowerCase(Locale.ROOT),
                    comando.primerNombre(), comando.primerApellido(), comando.password(),
                    InstitutionalRole.ESTUDIANTE).conVerificacionCorreo());
            return true;
        } catch (final IdentityProviderPort.IdentityProviderException exception) {
            if (exception.esConflicto()) {
                // La persona ya tiene una cuenta en el proveedor que no es la de este registro: no se revela (H-40), solo se registra.
                LOGGER.warn("El proveedor de identidad ya tiene una cuenta para el usuario {} registrado por QR; se responde sin revelarlo.",
                        matricula.idUsuario());
                return false;
            }
            // N2: la matricula ya esta confirmada; la cuenta queda pendiente de sincronizacion (se reconcilia) y no se envia aviso
            // de verificacion porque aun no hay cuenta. La respuesta es la misma que la de un alta nueva (H-40).
            DesfaseIdentidadRegistrador.aprovisionamientoPendiente(desfases, matricula.idUsuario(), exception, LOGGER);
            return false;
        }
    }

    /**
     * H-40: aviso de mejor esfuerzo al titular de la cuenta que ya existe. El destinatario es solo el idUsuario del titular (la cola
     * resuelve su correo registrado); el cuerpo no lleva datos del formulario.
     */
    private void avisarCuentaExistente(final MatriculaQrRepositoryPort.MatriculaRealizada matricula) {
        try {
            notificacionPort.notificar(new Notificacion(
                    Notificacion.TIPO_REGISTRO_CUENTA_EXISTENTE,
                    "Ya tiene una cuenta en la plataforma de asistencia",
                    "Alguien intentó registrarse por código QR con su documento o su correo, pero usted ya tiene una cuenta.",
                    List.of(new Notificacion.Destinatario(InstitutionalRole.ESTUDIANTE.name(), matricula.idUsuario(), null, null)),
                    Map.of("enlace", urlPlataforma.isEmpty() ? PLATAFORMA_SIN_ENLACE : urlPlataforma)));
        } catch (final RuntimeException exception) {
            LOGGER.warn("No fue posible registrar el aviso de cuenta existente del usuario {}: {}",
                    matricula.idUsuario(), exception.getClass().getSimpleName());
        }
    }

    /** Aviso de mejor esfuerzo: el registro ya quedo confirmado. No lleva correo ni token. */
    private void avisarVerificacionCorreo(final Comando comando, final MatriculaQrRepositoryPort.MatriculaRealizada matricula) {
        try {
            notificacionPort.notificar(new Notificacion(
                    Notificacion.TIPO_VERIFICACION_CORREO,
                    "Verifique su correo institucional",
                    "Se registro una cuenta a su nombre en la plataforma de asistencia. Verifique su correo institucional.",
                    List.of(new Notificacion.Destinatario(InstitutionalRole.ESTUDIANTE.name(), matricula.idUsuario(), null, null)),
                    Map.of("nombre", comando.primerNombre())));
        } catch (final RuntimeException exception) {
            LOGGER.warn("No fue posible registrar el aviso de verificacion de correo del usuario {}: {}",
                    matricula.idUsuario(), exception.getClass().getSimpleName());
        }
    }

    private static void exigirDatos(final Comando comando) {
        if (comando.tipoIdentificacionId() == null || comando.numeroIdentificacion() == null
                || estaVacio(comando.primerNombre()) || estaVacio(comando.primerApellido())
                || estaVacio(comando.correo()) || estaVacio(comando.password())) {
            throw new ValidationException(MensajeUsuarioErrorCode.VAL_APP_062);
        }
    }

    private static boolean estaVacio(final String valor) {
        return valor == null || valor.isBlank();
    }

    private static String vacioSiNulo(final String valor) {
        return valor == null ? "" : valor;
    }
}
