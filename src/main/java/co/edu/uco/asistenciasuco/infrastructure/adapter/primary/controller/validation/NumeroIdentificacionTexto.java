package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.validation;

import co.edu.uco.asistenciasuco.crosscutting.validation.ValidationHelper;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Numero de identificacion que llega como texto (TD-006): entre 4 y 20 letras o digitos, sin espacios.
 * {@code null} y el texto vacio son validos: la obligatoriedad la declara {@code @NotBlank}. Se reporta como
 * {@code FIELD_INVALID_FORMAT}.
 */
@Documented
@Constraint(validatedBy = NumeroIdentificacionTexto.Validator.class)
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface NumeroIdentificacionTexto {

    String message() default "El numero de identificacion debe tener entre 4 y 20 caracteres, solo letras y numeros, sin espacios.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    /** Implementacion de la restriccion. */
    final class Validator implements ConstraintValidator<NumeroIdentificacionTexto, String> {
        @Override
        public boolean isValid(final String value, final ConstraintValidatorContext context) {
            return ValidationHelper.isIdentificationNumberText(value);
        }
    }
}
