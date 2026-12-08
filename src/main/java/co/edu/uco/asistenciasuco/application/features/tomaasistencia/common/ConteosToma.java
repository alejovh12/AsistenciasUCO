package co.edu.uco.asistenciasuco.application.features.tomaasistencia.common;

/** PAG-SERVIDOR lote 6: conteos de TODA la toma (sin filtro ni busqueda), calculados por la base de datos. */
public record ConteosToma(
        int totalEstudiantes,
        int totalPresentes,
        int totalAusentes,
        int totalExcusas,
        int totalSinRegistro,
        int totalMarcadosAlCerrar
) {

    public static final ConteosToma VACIOS = new ConteosToma(0, 0, 0, 0, 0, 0);
}
