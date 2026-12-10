package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.validation;

import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.coordinador.request.GuardarAsignaturaRequest;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.grupo.request.ActualizarGrupoRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** E2E V2B-025 (horasSemanales nulo) y V2B-061 (cupo 0 o negativo): rechazo 400 por validacion del cuerpo. */
class RequestsP1ValidacionTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private static GuardarAsignaturaRequest asignatura(final Integer horas) {
        final GuardarAsignaturaRequest r = new GuardarAsignaturaRequest();
        r.setCodigo("MAT101");
        r.setNombre("Matematicas");
        r.setCreditos(3);
        r.setSemestreNumero(1);
        r.setNombreArea("Ciencias basicas");
        r.setHorasSemanales(horas);
        return r;
    }

    private Set<String> campos(final Object request) {
        return validator.validate(request).stream().map(v -> v.getPropertyPath().toString()).collect(Collectors.toSet());
    }

    @Test
    void horas_semanales_nulas_se_rechazan() {
        assertTrue(campos(asignatura(null)).contains("horasSemanales"));
    }

    @Test
    void horas_semanales_validas_se_aceptan() {
        assertFalse(campos(asignatura(4)).contains("horasSemanales"));
    }

    @Test
    void cupo_cero_o_negativo_se_rechaza() {
        for (final int cupo : new int[]{0, -5}) {
            final ActualizarGrupoRequest r = new ActualizarGrupoRequest();
            r.setCupoMaximo(cupo);
            assertTrue(campos(r).contains("cupoMaximo"), "cupo " + cupo);
        }
    }

    @Test
    void cupo_positivo_o_ausente_se_acepta() {
        final ActualizarGrupoRequest r = new ActualizarGrupoRequest();
        assertFalse(campos(r).contains("cupoMaximo"));
        r.setCupoMaximo(30);
        assertFalse(campos(r).contains("cupoMaximo"));
    }
}
