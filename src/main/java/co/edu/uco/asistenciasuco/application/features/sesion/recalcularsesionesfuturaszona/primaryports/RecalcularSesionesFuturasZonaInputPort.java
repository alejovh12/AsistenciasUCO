package co.edu.uco.asistenciasuco.application.features.sesion.recalcularsesionesfuturaszona.primaryports;

/**
 * UTC-ZONA-001: el job diario del servidor guarda la hora local y la zona de las sesiones futuras y vuelve a calcular su
 * instante UTC si cambiaron las reglas de la zona. Devuelve cuantas sesiones cambiaron de instante en la pasada.
 */
public interface RecalcularSesionesFuturasZonaInputPort {

    int execute();
}
