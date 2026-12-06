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
     * @param huerfanosPendientes huerfanos cuyo borrado de objeto estaba pendiente y se reintento (TD-130)
     * @param huerfanosBorrados   de ellos, los que quedaron con el borrado registrado en la BD
     * @param huerfanosFallidos   de ellos, los que siguen pendientes (se reintentan en la siguiente pasada)
     */
    record Resultado(int vencidos, int depurados, int fallidos, int huerfanosPendientes, int huerfanosBorrados, int huerfanosFallidos) {

        /** Pasada sin reintento de huerfanos (contrato original de TD-CULM001-D-04). */
        public Resultado(final int vencidos, final int depurados, final int fallidos) {
            this(vencidos, depurados, fallidos, 0, 0, 0);
        }
    }
}
