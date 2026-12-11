package co.edu.uco.asistenciasuco.application.features.tipoidentificacion.domain;

/**
 * TD-006B: regla de formato del numero de identificacion de un tipo de documento, leida del catalogo de la BD
 * (TipoIdentificacion.admiteLetras, longitudMinima, longitudMaxima). La BD la aplica al dar de alta o corregir un
 * documento; aqui solo se transporta para que el cliente ayude al usuario. Valores nulos: regla desconocida.
 */
public record ReglaNumeroIdentificacion(Boolean admiteLetras, Integer longitudMinima, Integer longitudMaxima) {

    /** Regla desconocida (el origen no la entrego). */
    public static final ReglaNumeroIdentificacion SIN_REGLA = new ReglaNumeroIdentificacion(null, null, null);
}
