package org.resume.s3filemanager.audit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Помечает методы, выполнение которых нужно записывать в аудит.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Auditable {

    AuditOperation operation();

    ResourceType resourceType() default ResourceType.UNKNOWN;

}
