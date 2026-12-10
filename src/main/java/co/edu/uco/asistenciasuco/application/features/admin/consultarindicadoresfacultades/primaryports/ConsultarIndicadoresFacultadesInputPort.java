package co.edu.uco.asistenciasuco.application.features.admin.consultarindicadoresfacultades.primaryports;

import co.edu.uco.asistenciasuco.application.primaryports.InteractorWithReturn;

import java.util.UUID;

/**
 * E2E P3 Ola 1 F5. Admin &gt; Facultades: los cuatro indicadores de la cabecera (total, activas, inactivas y con decano titular) calculados en
 * la base ({@code usp_consultar_indicadores_facultades}); la pantalla ya no pide {@code GET /admin/facultades} completo para contarlas.
 */
public interface ConsultarIndicadoresFacultadesInputPort
        extends InteractorWithReturn<ConsultarIndicadoresFacultadesInputPort.Comando, ConsultarIndicadoresFacultadesInputPort.Resultado> {

    record Comando(UUID usuarioEjecutor) {
    }

    record Resultado(int total, int activas, int inactivas, int conDecano) {
    }
}
