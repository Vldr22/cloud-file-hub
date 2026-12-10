package org.resume.s3filemanager.audit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.resume.s3filemanager.constant.SecurityConstants;
import org.resume.s3filemanager.dto.RegisterRequest;
import org.resume.s3filemanager.enums.CommonResponseStatus;
import org.resume.s3filemanager.security.AuthenticatedUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/**
 * Публикует события аудита для методов, помеченных {@link Auditable}.
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class AuditAspect {

    private final AuditEventPublisher auditEventPublisher;

    /**
     * Публикует результат выполнения метода и повторно выбрасывает исходное исключение при ошибке.
     */
    @Around("@annotation(org.resume.s3filemanager.audit.Auditable)")
    public Object auditOperation(ProceedingJoinPoint joinPoint) throws Throwable {

        MethodSignature methodSignature = (MethodSignature) joinPoint.getSignature();
        Auditable auditable = methodSignature.getMethod().getAnnotation(Auditable.class);

        AuditOperation operation = auditable.operation();
        ResourceType resourceType = auditable.resourceType();
        String actorUsername = getActorUsername();

        try {
            Object result = joinPoint.proceed();

            String resourceId = extractResourceId(joinPoint.getArgs());
            auditEventPublisher.publish(
                    actorUsername,
                    operation,
                    resourceType,
                    resourceId,
                    CommonResponseStatus.SUCCESS,
                    null
            );

            return result;

        } catch (Throwable e) {
            String resourceId = extractResourceId(joinPoint.getArgs());
            auditEventPublisher.publish(
                    actorUsername,
                    operation,
                    resourceType,
                    resourceId,
                    CommonResponseStatus.ERROR,
                    e.getMessage()
            );
            throw e;
        }
    }

    private String getActorUsername() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return SecurityConstants.ANONYMOUS;
        }

        Object principal = authentication.getPrincipal();
        return principal instanceof AuthenticatedUser user
                ? user.username()
                : SecurityConstants.ANONYMOUS;
    }

    /**
     * Ищет идентификатор ресурса среди аргументов; если не находит, возвращает {@link SecurityConstants#UNKNOWN}.
     */
    private String extractResourceId(Object[] args) {
        for (Object arg : args) {
            if (arg instanceof RegisterRequest request) {
                return request.username();
            }

            if (arg instanceof MultipartFile file) {
                String filename = file.getOriginalFilename();
                if (filename != null && !filename.isBlank()) {
                    return filename;
                }
            }

            if (arg instanceof String str && !str.isBlank()) {
                return str;
            }
        }

        return SecurityConstants.UNKNOWN;
    }
}
