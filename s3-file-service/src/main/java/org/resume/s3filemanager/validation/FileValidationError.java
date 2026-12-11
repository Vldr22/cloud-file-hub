package org.resume.s3filemanager.validation;

import org.resume.s3filemanager.enums.FileValidationErrorType;

public record FileValidationError(
        FileValidationErrorType type,
        String message) {
}
