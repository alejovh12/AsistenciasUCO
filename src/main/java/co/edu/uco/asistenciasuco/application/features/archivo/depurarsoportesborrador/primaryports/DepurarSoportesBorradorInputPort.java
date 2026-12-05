package co.edu.uco.asistenciasuco.application.features.archivo.depurarsoportesborrador.primaryports;

import co.edu.uco.asistenciasuco.application.features.archivo.depurarsoportesborrador.primaryports.DepurarSoportesBorradorInputPort.Resultado;
import co.edu.uco.asistenciasuco.application.primaryports.InteractorWithoutInputWithReturn;

/** DEUDA-001 P3 (TD-CULM001-D-04): una pasada de depuracion de soportes en borrador vencidos. */
public interface DepurarSoportesBorradorInputPort extends InteractorWithoutInputWithReturn<Resultado> {

    /**
     * Resumen de la pasada.
     *
     * @param vencidos  soportes borrador vencidos que se procesaron (acotados por el maximo por corrida)
     * @param depurados soportes cuyo objeto se borro (o ya no existia) y cuya fila quedo marcada huerfana
     * @param fallidos  soportes que no se pudieron depurar en esta pasada (se reintentan en la siguiente)
     */
    record Resultado(int vencidos, int depurados, int fallidos) {
    }
}
