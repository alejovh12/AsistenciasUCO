package co.edu.uco.asistenciasuco.infrastructure.audit.web;

import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.decano.DecanoCoordinadorGestionController;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.decano.DecanoPortalController;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.matriculaqr.EstudianteMatriculaQrController;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.matriculaqr.MatriculaQrPublicaController;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.sesion.SesionController;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.sesion.v2.SesionV2Controller;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** H-62 / HU172: las mutaciones del estudiante (matricula QR), de la sesion y del coordinador dejan rastro en la auditoria. */
class AuditCoberturaMutacionesTest {

    private static void exigeAccion(final Class<?> controller, final String metodo, final String accion) {
        final Method m = Arrays.stream(controller.getDeclaredMethods()).filter(x -> x.getName().equals(metodo)).findFirst()
                .orElseThrow(() -> new AssertionError(controller.getSimpleName() + "." + metodo + " no existe"));
        final AuditableOperation auditoria = m.getAnnotation(AuditableOperation.class);
        assertNotNull(auditoria, controller.getSimpleName() + "." + metodo + " sin @AuditableOperation");
        assertEquals(accion, auditoria.action());
    }

    @Test
    void matricula_por_qr_del_estudiante_y_alta_publica_se_auditan() {
        exigeAccion(EstudianteMatriculaQrController.class, "validar", "VALIDAR_MATRICULA_QR_ESTUDIANTE");
        exigeAccion(EstudianteMatriculaQrController.class, "matricularGrupo", "MATRICULAR_ESTUDIANTE_QR");
        exigeAccion(MatriculaQrPublicaController.class, "registrar", "REGISTRAR_ESTUDIANTE_QR_PUBLICO");
    }

    @Test
    void actualizar_o_reprogramar_sesion_se_audita_en_v1_y_v2() {
        exigeAccion(SesionController.class, "actualizarSesion", "ACTUALIZAR_SESION");
        exigeAccion(SesionController.class, "actualizarSesionLegacy", "ACTUALIZAR_SESION");
        exigeAccion(SesionV2Controller.class, "actualizarSesion", "ACTUALIZAR_SESION");
    }

    @Test
    void alta_actualizacion_y_estado_de_coordinador_se_auditan() {
        exigeAccion(DecanoPortalController.class, "crearCoordinador", "CREAR_COORDINADOR");
        exigeAccion(DecanoCoordinadorGestionController.class, "actualizarCoordinador", "ACTUALIZAR_COORDINADOR");
        exigeAccion(DecanoCoordinadorGestionController.class, "cambiarEstadoCoordinador", "CAMBIAR_ESTADO_COORDINADOR");
    }

    /** E2E P1 (N6, V2B-012): programas, planes, asignaturas, grupos y cupo dejan rastro en la auditoria. */
    @Test
    void programas_planes_asignaturas_y_grupos_se_auditan() {
        final String pc = "co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.";
        exigeAccion(clase(pc + "decano.DecanoProgramaController"), "crear", "CREAR_PROGRAMA");
        exigeAccion(clase(pc + "decano.DecanoProgramaController"), "actualizar", "ACTUALIZAR_PROGRAMA");
        exigeAccion(clase(pc + "decano.DecanoProgramaController"), "cambiarEstado", "CAMBIAR_ESTADO_PROGRAMA");
        exigeAccion(clase(pc + "coordinador.CoordinadorPortalController"), "crearPlanEstudio", "CREAR_PLAN_ESTUDIO");
        exigeAccion(clase(pc + "coordinador.CoordinadorPortalController"), "actualizarPlanEstudio", "ACTUALIZAR_PLAN_ESTUDIO");
        exigeAccion(clase(pc + "coordinador.CoordinadorPortalController"), "toggleEstadoPlanEstudio", "CAMBIAR_ESTADO_PLAN_ESTUDIO");
        exigeAccion(clase(pc + "coordinador.CoordinadorPortalController"), "crearAsignaturaPlan", "CREAR_ASIGNATURA");
        exigeAccion(clase(pc + "coordinador.CoordinadorPortalController"), "actualizarAsignaturaPlan", "ACTUALIZAR_ASIGNATURA");
        exigeAccion(clase(pc + "coordinador.CoordinadorPortalController"), "toggleEstadoAsignatura", "CAMBIAR_ESTADO_ASIGNATURA");
        exigeAccion(clase(pc + "coordinador.AsignaturaPlanController"), "asociar", "ASOCIAR_ASIGNATURA_PLAN");
        exigeAccion(clase(pc + "coordinador.AsignaturaPlanController"), "desvincular", "DESVINCULAR_ASIGNATURA_PLAN");
        exigeAccion(clase(pc + "grupo.GrupoController"), "crearGrupo", "CREAR_GRUPO");
        exigeAccion(clase(pc + "grupo.GrupoController"), "actualizarGrupo", "ACTUALIZAR_GRUPO");
    }

    private static Class<?> clase(final String nombre) {
        try {
            return Class.forName(nombre);
        } catch (final ClassNotFoundException e) {
            throw new AssertionError(nombre + " no existe", e);
        }
    }
}
