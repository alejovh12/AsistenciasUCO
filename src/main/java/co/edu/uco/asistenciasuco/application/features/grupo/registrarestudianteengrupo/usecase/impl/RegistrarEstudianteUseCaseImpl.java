package co.edu.uco.asistenciasuco.application.features.grupo.registrarestudianteengrupo.usecase.impl;


import co.edu.uco.asistenciasuco.application.secondaryports.repository.projection.EstudianteBusquedaRepositoryProjection;
import co.edu.uco.asistenciasuco.application.features.grupo.exception.GrupoErrorCode;
import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import co.edu.uco.asistenciasuco.application.features.usuario.correoinstitucional.CorreoInstitucionalPolicy;
import co.edu.uco.asistenciasuco.application.features.usuario.exception.UsuarioErrorCode;
import co.edu.uco.asistenciasuco.application.exception.business.ConflictException;
import co.edu.uco.asistenciasuco.application.exception.internal.InternalApplicationException;
import co.edu.uco.asistenciasuco.application.features.grupo.registrarestudianteengrupo.usecase.RegistrarEstudianteUseCase;
import co.edu.uco.asistenciasuco.application.features.grupo.registrarestudianteengrupo.usecase.domain.RegistrarEstudianteDomain;
import co.edu.uco.asistenciasuco.application.features.grupo.registrarestudianteengrupo.usecase.entity.RegistrarEstudianteResultadoEntity;
import co.edu.uco.asistenciasuco.application.features.grupo.registrarestudianteengrupo.usecase.mapper.RegistrarEstudianteIdentityMapper;
import co.edu.uco.asistenciasuco.application.features.grupo.registrarestudianteengrupo.usecase.mapper.RegistrarEstudianteRepositoryMapper;
import co.edu.uco.asistenciasuco.application.features.identidad.activacioncuenta.ActivacionCuentaService;
import co.edu.uco.asistenciasuco.application.secondaryports.identity.IdentityProviderPort;
import co.edu.uco.asistenciasuco.application.secondaryports.identity.UsuarioSincronizacionIdentidadPort;
import co.edu.uco.asistenciasuco.application.secondaryports.identity.dto.CuentaIdentidadDTO;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.GrupoRepositoryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.UsuarioRepositoryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.projection.RegistrarEstudianteRepositoryProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.projection.UsuarioIdentidadRepositoryProjection;
import co.edu.uco.asistenciasuco.application.security.InstitutionalRole;
import co.edu.uco.asistenciasuco.crosscutting.exception.CrosscuttingException;
import co.edu.uco.asistenciasuco.crosscutting.util.ObjectHelper;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;
import java.util.Objects;
import java.util.UUID;

/**
 * Implementacion del caso de uso registrar estudiante en grupo.
 *
 * <p>Flujo DB-first: el command contra {@link GrupoRepositoryPort} debe terminar exitosamente
 * antes de invocar {@link IdentityProviderPort}. Un fallo de Identity posterior al commit de DB
 * nunca intenta deshacer la operacion de base de datos (no hay rollback distribuido DB-IdP;
 * ver {@link IdentityProviderPort#eliminarCuenta(String)}).</p>
 */
public final class RegistrarEstudianteUseCaseImpl implements RegistrarEstudianteUseCase {

    private static final Logger LOGGER = LoggerFactory.getLogger(RegistrarEstudianteUseCaseImpl.class);

    private static final InstitutionalRole ROL_ESTUDIANTE = InstitutionalRole.ESTUDIANTE;
    private static final String OPERACION_APROVISIONAR = "APROVISIONAR";

    private final GrupoRepositoryPort grupoRepositoryPort;
    private final UsuarioRepositoryPort usuarioRepositoryPort;
    private final IdentityProviderPort identityProviderPort;
    private final CorreoInstitucionalPolicy dominioCorreoPolicy;
    private final ActivacionCuentaService activacion;
    private final UsuarioSincronizacionIdentidadPort desfases;

    public RegistrarEstudianteUseCaseImpl(
            final GrupoRepositoryPort grupoRepositoryPort,
            final UsuarioRepositoryPort usuarioRepositoryPort,
            final IdentityProviderPort identityProviderPort,
            final CorreoInstitucionalPolicy dominioCorreoPolicy,
            final ActivacionCuentaService activacion,
            final UsuarioSincronizacionIdentidadPort desfases
    ) {
        this.grupoRepositoryPort = Objects.requireNonNull(grupoRepositoryPort, "El puerto de salida GrupoRepositoryPort es obligatorio.");
        this.usuarioRepositoryPort = Objects.requireNonNull(usuarioRepositoryPort, "El puerto de salida UsuarioRepositoryPort es obligatorio.");
        this.identityProviderPort = Objects.requireNonNull(identityProviderPort, "El puerto IdentityProviderPort es obligatorio.");
        this.dominioCorreoPolicy = Objects.requireNonNull(dominioCorreoPolicy, "CorreoInstitucionalPolicy es obligatoria.");
        this.activacion = Objects.requireNonNull(activacion, "ActivacionCuentaService es obligatorio.");
        this.desfases = Objects.requireNonNull(desfases, "UsuarioSincronizacionIdentidadPort es obligatorio.");
    }

    @Override
    public RegistrarEstudianteResultadoEntity execute(final RegistrarEstudianteDomain solicitud) {
        if (ObjectHelper.isNull(solicitud)) {
            throw new CrosscuttingException("El dominio para registrar estudiante en grupo es obligatorio.");
        }
        final RegistrarEstudianteDomain domain = resolverEstudianteExistenteSinCorreo(solicitud);
        final boolean usuarioExistente = validarConflictoIdentidadUsuario(domain);
        // IDENT-001: un alta nueva exige correo institucional (un usuario existente no se revalida). Se rechaza antes
        // de tocar la base de datos o el proveedor de identidad; el SP repite la regla como autoridad final.
        if (!usuarioExistente) {
            dominioCorreoPolicy.exigir(domain.getCorreo());
        }
        final RegistrarEstudianteRepositoryProjection resultado = grupoRepositoryPort.registrarEstudianteEnGrupo(
                RegistrarEstudianteRepositoryMapper.toRepositoryDTO(domain)
        );

        // DB SUCCESS a partir de aqui: Identity nunca se invoca antes de este punto.
        final UsuarioIdentidadRepositoryProjection usuarioCanonico = resolverUsuarioPostCommand(domain);
        // IDENT-002: sin contrasena en el registro. Una cuenta nueva nace deshabilitada y sin credencial y el estudiante la
        // activa con el enlace del correo; una cuenta existente no cambia.
        final CuentaIdentidadDTO cuenta = provisionarIdentidad(domain, usuarioCanonico, !usuarioExistente);
        if (cuenta != null && cuenta.newlyCreated()) {
            activacion.avisar(usuarioCanonico.id(), usuarioCanonico.primerNombre(), ROL_ESTUDIANTE);
        }

        return RegistrarEstudianteRepositoryMapper.toUseCaseEntity(resultado);
    }

    /**
     * CULM-001 A.2-15 (DEC-027, REVIEW-3 B1): sin correo, el estudiante se resuelve con la MISMA busqueda del modal
     * ({@code usp_buscar_estudiante_por_documento_grupo}: titularidad del ejecutor, fila Estudiante y misma institucion o
     * sin vinculos, dentro del SP). Con 0 filas se responde 400 {@code FIELD_REQUIRED} (correo) sin llamar al SP de
     * matricula. El correo real sale del {@code idEstudiante} devuelto, nunca de un documento libre, y no se usa
     * {@code consultarUsuarioPorIdentificacion} para resolverlo. Despues sigue el flujo actual (IDN_001).
     */
    private RegistrarEstudianteDomain resolverEstudianteExistenteSinCorreo(final RegistrarEstudianteDomain solicitud) {
        if (!solicitud.esPendienteDeResolverPorDocumento()) {
            return solicitud;
        }
        if (solicitud.getTipoIdentificacionId() == null || solicitud.getNumeroIdentificacion() == null) {
            throw new ValidationException(GrupoErrorCode.ERR_CORREO_REQUERIDO_MATRICULA);
        }
        final EstudianteBusquedaRepositoryProjection estudiante = grupoRepositoryPort.buscarEstudiantePorDocumento(
                        solicitud.getGrupoId(), solicitud.getTipoIdentificacionId(), solicitud.getNumeroIdentificacion(),
                        solicitud.getUsuarioEjecutor())
                .orElseThrow(() -> new ValidationException(GrupoErrorCode.ERR_CORREO_REQUERIDO_MATRICULA));
        final String correo = usuarioRepositoryPort.consultarCorreoPorEstudiante(estudiante.idEstudiante())
                .orElseThrow(() -> new ValidationException(GrupoErrorCode.ERR_CORREO_REQUERIDO_MATRICULA));
        return solicitud.resueltoCon(correo, estudiante.primerApellido(), estudiante.segundoApellido(),
                estudiante.primerNombre(), estudiante.segundoNombre());
    }

    /**
     * Resuelve el UUID institucional definitivo DESPUES del command, usando la identificacion
     * (tipo + numero) como referencia. El SP solo reutiliza un usuario cuando correo y documento
     * ya apuntaban al mismo usuario (o crea uno nuevo si ninguno existia); un usuario identificado
     * por una sola clave es conflicto IDN_001 y nunca llega aqui.
     */
    private UsuarioIdentidadRepositoryProjection resolverUsuarioPostCommand(final RegistrarEstudianteDomain domain) {
        return usuarioRepositoryPort.consultarUsuarioPorIdentificacion(
                domain.getTipoIdentificacionId(), domain.getNumeroIdentificacion()
        ).filter(usuario -> usuario.id() != null && usuario.correo() != null && !usuario.correo().isBlank())
        .orElseThrow(() -> new InternalApplicationException(
                "No fue posible resolver la identidad institucional canonica del usuario despues de "
                        + "registrar el estudiante en el grupo."
        ));
    }

    /**
     * Un fallo de Identity en este punto (DB ya confirmada) nunca responde 500 ni deshace la base de datos (no hay rollback
     * distribuido DB-IdP; ver {@link IdentityProviderPort#eliminarCuenta(String)}). N2 (ola 5): igual que el alta de decano, la
     * cuenta queda {@code PENDIENTE_SINCRONIZACION}: se registra el desfase y la reconciliacion de acceso
     * ({@code AccesoCuentaService#reconciliar}) crea la cuenta que falta y envia el aviso de activacion. Solo un conflicto de
     * una cuenta nueva (correo o usuario ya usados en el proveedor) sigue siendo un 409 de negocio.
     */
    private CuentaIdentidadDTO provisionarIdentidad(
            final RegistrarEstudianteDomain domain,
            final UsuarioIdentidadRepositoryProjection usuarioCanonico,
            final boolean requiereVerificacionCorreo
    ) {
        try {
            // IDENT-002: siempre con verificacion; sin contrasena, una cuenta que falte en el proveedor solo se habilita
            // cuando su titular la activa (una cuenta existente se devuelve sin modificarla).
            return identityProviderPort.crearCuenta(RegistrarEstudianteIdentityMapper
                    .toCrearCuentaIdentidadDTO(domain, usuarioCanonico, ROL_ESTUDIANTE).conVerificacionCorreo());
        } catch (final IdentityProviderPort.IdentityProviderException exception) {
            if (exception.esConflicto() && requiereVerificacionCorreo) {
                // Correo o usuario ya usados por otra cuenta del proveedor: 409 de negocio, no 500.
                throw new ConflictException(UsuarioErrorCode.ERR_UNICIDAD_CORREO);
            }
            LOGGER.atWarn()
                    .addKeyValue("eventType", "IDENTITY_PROVISIONING_DRIFT")
                    .addKeyValue("idUsuario", usuarioCanonico.id())
                    .log("La cuenta de identidad del estudiante no pudo aprovisionarse; la matricula se conserva y la cuenta queda pendiente de sincronizacion.");
            registrarDesfase(usuarioCanonico.id(), exception);
            return null;
        }
    }

    private void registrarDesfase(final UUID idUsuario, final IdentityProviderPort.IdentityProviderException exception) {
        try {
            desfases.registrar(idUsuario, OPERACION_APROVISIONAR, String.valueOf(exception.getMessage()));
        } catch (final RuntimeException registro) {
            // Registrar el desfase no puede ocultar ni revertir la matricula ya confirmada en DB.
            LOGGER.atError()
                    .addKeyValue("eventType", "IDENTITY_DRIFT_REGISTRATION_FAILED")
                    .setCause(registro)
                    .log("No fue posible registrar el desfase de identidad.");
        }
    }

    private boolean validarConflictoIdentidadUsuario(final RegistrarEstudianteDomain domain) {
        final Optional<UUID> idPorCorreo = RegistrarEstudianteRepositoryMapper.toIdentidadId(
                usuarioRepositoryPort.consultarUsuarioPorCorreo(domain.getCorreo())
        );
        final Optional<UUID> idPorIdentificacion = RegistrarEstudianteRepositoryMapper.toIdentidadId(
                usuarioRepositoryPort.consultarUsuarioPorIdentificacion(
                        domain.getTipoIdentificacionId(),
                        domain.getNumeroIdentificacion()
                )
        );

        final boolean existePorCorreo = idPorCorreo.isPresent();
        final boolean existePorDocumento = idPorIdentificacion.isPresent();

        // Regla DB (IDN_001): solo se reutiliza si correo y documento resuelven al MISMO usuario;
        // solo una clave, o claves de usuarios distintos, es conflicto de identidad.
        if (existePorCorreo != existePorDocumento) {
            throw new ConflictException(UsuarioErrorCode.ERR_IDENTIDAD_USUARIO_CONFLICTO);
        }
        if (existePorCorreo && !idPorCorreo.get().equals(idPorIdentificacion.get())) {
            throw new ConflictException(UsuarioErrorCode.ERR_IDENTIDAD_USUARIO_CONFLICTO);
        }
        return existePorCorreo;
    }
}
