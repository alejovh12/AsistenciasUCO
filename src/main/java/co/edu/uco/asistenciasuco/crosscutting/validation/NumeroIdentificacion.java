package co.edu.uco.asistenciasuco.crosscutting.validation;

import java.util.Locale;

/**
 * TD-006: regla unica del numero de identificacion como texto (espejo de {@code dbo.ufn_validar_numero_identificacion} y del
 * frontend). Se recorta, debe tener entre 4 y 20 caracteres ASCII (letras A-Z y digitos, sin espacios) y se guarda en
 * mayusculas. La validacion se hace sobre el texto recortado antes de subirlo a mayusculas, para no aceptar caracteres que
 * cambian al convertirlos (por ejemplo la eszett).
 */
public final class NumeroIdentificacion {

    public static final int MIN_LONGITUD = 4;
    public static final int MAX_LONGITUD = 20;

    private NumeroIdentificacion() {
    }

    /** Recorta y sube a mayusculas; {@code null} si es nulo o vacio. No valida el formato. */
    public static String normalizar(final String valor) {
        if (valor == null) {
            return null;
        }
        final String recortado = valor.trim();
        return recortado.isEmpty() ? null : recortado.toUpperCase(Locale.ROOT);
    }

    /** {@code true} si el texto recortado cumple el formato; nulo o vacio no lo cumple. */
    public static boolean esValido(final String valor) {
        if (valor == null) {
            return false;
        }
        final String recortado = valor.trim();
        final int longitud = recortado.length();
        if (longitud < MIN_LONGITUD || longitud > MAX_LONGITUD) {
            return false;
        }
        for (int i = 0; i < longitud; i++) {
            if (!esAlfanumericoAscii(recortado.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    private static boolean esAlfanumericoAscii(final char c) {
        return (c >= '0' && c <= '9') || (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z');
    }
}
