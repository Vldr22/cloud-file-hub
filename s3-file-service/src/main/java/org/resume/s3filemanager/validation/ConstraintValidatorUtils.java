package org.resume.s3filemanager.validation;

import jakarta.validation.ConstraintValidatorContext;
import lombok.experimental.UtilityClass;

/**
 * Вспомогательные методы для валидаторов Bean Validation.
 */
@UtilityClass
public class ConstraintValidatorUtils {

    public boolean addViolation(ConstraintValidatorContext context, String message) {
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(message)
                .addConstraintViolation();
        return false;
    }

}
