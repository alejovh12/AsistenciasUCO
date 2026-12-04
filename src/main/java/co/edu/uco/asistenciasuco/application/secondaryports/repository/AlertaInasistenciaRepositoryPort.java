package co.edu.uco.asistenciasuco.application.secondaryports.repository;

import co.edu.uco.asistenciasuco.application.features.alertainasistencia.common.ResultadoEvaluacion;
import co.edu.uco.asistenciasuco.application.features.alertainasistencia.common.PaginaAlertas;
import co.edu.uco.asistenciasuco.application.features.alertainasistencia.common.ResultadoResolutores;
import co.edu.uco.asistenciasuco.application.features.alertainasistencia.common.RevisionPendienteDocente;
import java.util.List;
import java.util.UUID;

/**
 * CULM-001 C.1 (HU026C): motor de alertas de inasistencia, grupos pendientes del job, alertas del estudiante y
 * actualizacion de resolutores. La DB decide todo (umbrales por horas, ambito, escalamiento); el backend solo avisa.
 */
public interface AlertaInasistenciaRepositoryPort {

    /** {@code usp_evaluar_alertas_inasistencia_grupo} (comando de sistema). */
    ResultadoEvaluacion evaluar(UUID grupoId, UUID estudianteGrupoId);

    /** {@code usp_consultar_grupos_pendientes_evaluacion_alertas}; con {@code periodoId} todos los grupos del periodo. */
    List<UUID> consultarGruposPendientes(Integer lote, UUID periodoId);

    /** {@code usp_consultar_alertas_estudiante}. */
    PaginaAlertas consultarAlertasEstudiante(UUID usuarioId, int pagina, int tamano, boolean soloNoLeidas, boolean soloVigentes, UUID grupoId);

    /** {@code usp_actualizar_resolutores_revisiones_cancelacion} (job). */
    ResultadoResolutores actualizarResolutores(Integer lote);

    /**
     * E2E H-19: las {@code limite} revisiones del grupo (o de una matricula) que esperan al docente titular, de la mas reciente a la mas
     * antigua (lectura de {@code uv_revision_cancelacion}). La reapertura de una revision rechazada cuenta en {@code revisionesCreadas} pero
     * no trae novedad; con ese conteo como limite, las mas recientes son las que acaba de crear o reabrir la evaluacion.
     */
    List<RevisionPendienteDocente> consultarRevisionesPendientesDocente(UUID grupoId, UUID estudianteGrupoId, int limite);








}
