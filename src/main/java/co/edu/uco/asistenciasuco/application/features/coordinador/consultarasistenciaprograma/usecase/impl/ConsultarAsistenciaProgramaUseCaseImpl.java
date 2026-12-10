package co.edu.uco.asistenciasuco.application.features.coordinador.consultarasistenciaprograma.usecase.impl;

import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.exception.catalog.MensajeUsuarioErrorCode;
import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import co.edu.uco.asistenciasuco.application.features.coordinador.consultarasistenciaprograma.usecase.ConsultarAsistenciaProgramaUseCase;
import co.edu.uco.asistenciasuco.application.features.coordinador.consultarasistenciaprograma.usecase.domain.SesionGrupoHorarioDomain;
import co.edu.uco.asistenciasuco.application.features.sesion.common.EstadoHorarioSesion;
import co.edu.uco.asistenciasuco.application.features.sesion.common.entity.SesionProcedenciaEntity;
import co.edu.uco.asistenciasuco.application.features.sesion.common.mapper.SesionProcedenciaMapper;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.AsistenciaProgramaQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.AsistenciaProgramaQueryPort.AsistenciaSesionProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.AsistenciaProgramaQueryPort.GrupoProgramaProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.AsistenciaProgramaQueryPort.Pagina;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.AsistenciaProgramaQueryPort.SesionGrupoProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimeAudienciaQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.SesionProcedenciaQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.security.InstitutionalScopePort;
import co.edu.uco.asistenciasuco.crosscutting.exception.ErrorDefinition;
import co.edu.uco.asistenciasuco.crosscutting.util.ObjectHelper;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * HU064/HU060/HU061. Exige un coordinador con programa (403 si no lo tiene) y valida paginacion y filtros; el
 * aislamiento por programa lo garantiza el provider DB, que filtra por el usuario ejecutor. Las sesiones de un grupo ademas exigen
 * el ambito del grupo (programa responsable, ACC_APP_017).
 */
public final class ConsultarAsistenciaProgramaUseCaseImpl implements ConsultarAsistenciaProgramaUseCase {

    static final int PAGINA_POR_DEFECTO = 1;
    static final int TAMANO_POR_DEFECTO = 10;
    static final int TAMANO_MAXIMO = 100;

    private final AsistenciaProgramaQueryPort queryPort;
    private final InstitutionalScopePort scopePort;
    private final SesionProcedenciaQueryPort procedenciaPort;
    private final RealtimeAudienciaQueryPort ambitoGrupoPort;

    public ConsultarAsistenciaProgramaUseCaseImpl(final AsistenciaProgramaQueryPort queryPort,
                                                  final InstitutionalScopePort scopePort,
                                                  final SesionProcedenciaQueryPort procedenciaPort,
                                                  final RealtimeAudienciaQueryPort ambitoGrupoPort) {
        this.queryPort = Objects.requireNonNull(queryPort, "AsistenciaProgramaQueryPort es obligatorio.");
        this.scopePort = Objects.requireNonNull(scopePort, "InstitutionalScopePort es obligatorio.");
        this.procedenciaPort = Objects.requireNonNull(procedenciaPort, "SesionProcedenciaQueryPort es obligatorio.");
        this.ambitoGrupoPort = Objects.requireNonNull(ambitoGrupoPort, "RealtimeAudienciaQueryPort es obligatorio.");
    }

    @Override
    public Pagina<GrupoProgramaProjection> consultarGrupos(final UUID usuario, final UUID idPeriodoAcademico,
                                                            final String busqueda, final String codigoCaracter,
                                                            final Integer pagina, final Integer tamano) {
        exigirCoordinador(usuario);
        return queryPort.consultarGrupos(usuario, idPeriodoAcademico, filtroTexto(busqueda), filtroTexto(codigoCaracter),
                pagina(pagina), tamano(tamano));
    }

    private static String filtroTexto(final String texto) {
        return ObjectHelper.isNull(texto) || texto.isBlank() ? null : texto.trim();
    }

    @Override
    public Pagina<SesionGrupoHorarioDomain> consultarSesionesGrupo(final UUID usuario, final UUID idGrupo,
                                                                    final LocalDate desde, final LocalDate hasta,
                                                                    final Integer pagina, final Integer tamano) {
        exigirCoordinador(usuario);
        exigirId(idGrupo, MensajeUsuarioErrorCode.VAL_APP_058);
        if (!ObjectHelper.isNull(desde) && !ObjectHelper.isNull(hasta) && desde.isAfter(hasta)) {
            throw new ValidationException(MensajeUsuarioErrorCode.VAL_APP_037);
        }
        // E2E P3 (V2B-106, Ola 3 F-07): un solo ambito (el del canal realtime, calculado en la BD): el coordinador solo ve las sesiones
        // de los grupos cuyo programa responsable coordina; otro grupo (de asignatura compartida o no) es 403 ACC_APP_017.
        if (!ambitoGrupoPort.consultar(usuario, idGrupo).esAmbitoLectura()) {
            throw new ForbiddenException(MensajeUsuarioErrorCode.ACC_APP_017);
        }
        final Pagina<SesionGrupoProjection> sesiones =
                queryPort.consultarSesionesGrupo(usuario, idGrupo, desde, hasta, pagina(pagina), tamano(tamano));
        return new Pagina<>(conHorario(idGrupo, sesiones), sesiones.total());
    }

    /**
     * APP-04: la pagina ya viene aislada por programa (provider DB); la procedencia temporal se consulta una sola vez,
     * solo para los ids de las sesiones de la pagina y solo si hay sesiones, y unicamente se aplica a filas del mismo
     * grupo e id. Sin procedencia CONFIRMADA no se ofrecen instantes.
     */
    private List<SesionGrupoHorarioDomain> conHorario(final UUID idGrupo,
                                                      final Pagina<SesionGrupoProjection> sesiones) {
        if (sesiones.elementos().isEmpty()) {
            return List.of();
        }
        final Set<UUID> ids = new LinkedHashSet<>();
        sesiones.elementos().stream().map(SesionGrupoProjection::id).filter(Objects::nonNull).forEach(ids::add);
        final Map<UUID, SesionProcedenciaEntity> procedencias = new HashMap<>();
        if (!ids.isEmpty()) {
            procedenciaPort.consultarSesionesPorIds(ids).stream()
                    .map(SesionProcedenciaMapper::toEntity)
                    .filter(p -> p.grupo() != null && p.grupo().equals(idGrupo))
                    .forEach(p -> procedencias.putIfAbsent(p.sesion(), p));
        }
        return sesiones.elementos().stream().map(s -> conHorario(s, procedencias.get(s.id()))).toList();
    }

    private static SesionGrupoHorarioDomain conHorario(final SesionGrupoProjection s,
                                                       final SesionProcedenciaEntity procedencia) {
        final boolean conProcedencia = procedencia != null;
        return new SesionGrupoHorarioDomain(s.id(), s.idGrupo(), s.codigoGrupo(), s.nombreGrupo(), s.nombre(),
                s.numero(), s.codigo(), s.numeroSemana(), s.fechaHoraInicio(), s.fechaHoraFin(),
                conProcedencia ? procedencia.fechaHoraInicioUtc() : null,
                conProcedencia ? procedencia.fechaHoraFinUtc() : null,
                conProcedencia ? procedencia.estadoTemporal() : EstadoHorarioSesion.INDETERMINADA,
                conProcedencia ? procedencia.cancelacion() : null,
                conProcedencia ? procedencia.estadoSolicitud() : null,
                conProcedencia && procedencia.pendienteAprobacion());
    }

    @Override
    public Pagina<AsistenciaSesionProjection> consultarAsistenciasSesion(final UUID usuario, final UUID idSesion,
                                                                          final Boolean asistio, final Integer pagina,
                                                                          final Integer tamano) {
        exigirCoordinador(usuario);
        exigirId(idSesion, MensajeUsuarioErrorCode.VAL_APP_072);
        return queryPort.consultarAsistenciasSesion(usuario, idSesion, asistio, pagina(pagina), tamano(tamano));
    }

    private void exigirCoordinador(final UUID usuario) {
        if (ObjectHelper.isNull(usuario) || scopePort.findProgramaIdByCoordinadorUsuario(usuario).isEmpty()) {
            throw new ForbiddenException(MensajeUsuarioErrorCode.ACC_APP_006);
        }
    }

    private static void exigirId(final UUID id, final ErrorDefinition mensaje) {
        if (ObjectHelper.isNull(id)) {
            throw new ValidationException(mensaje);
        }
    }

    private static int pagina(final Integer pagina) {
        if (ObjectHelper.isNull(pagina)) {
            return PAGINA_POR_DEFECTO;
        }
        if (pagina < 1) {
            throw new ValidationException(MensajeUsuarioErrorCode.VAL_APP_038);
        }
        return pagina;
    }

    private static int tamano(final Integer tamano) {
        if (ObjectHelper.isNull(tamano)) {
            return TAMANO_POR_DEFECTO;
        }
        if (tamano < 1 || tamano > TAMANO_MAXIMO) {
            throw ValidationException.conParametros(MensajeUsuarioErrorCode.VAL_APP_039, TAMANO_MAXIMO);
        }
        return tamano;
    }
}
