package com.actor.shared.audit;

import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Aspect
@Component
public class AuditAspect {

    private final AuditService auditService;

    public AuditAspect(AuditService auditService) {
        this.auditService = auditService;
    }

    @AfterReturning(pointcut = "@annotation(com.actor.shared.audit.Auditable)", returning = "result")
    public void afterAuditableMethod(JoinPoint joinPoint, Object result) {
        MethodSignature sig = (MethodSignature) joinPoint.getSignature();
        Method method = sig.getMethod();
        Auditable auditable = method.getAnnotation(Auditable.class);

        UUID userId = resolveUserId();
        UUID teamId = extractTeamId(joinPoint, sig);
        UUID entityId = extractEntityId(result);

        Map<String, Object> details = new HashMap<>();
        details.put("method", joinPoint.getSignature().getName());

        auditService.log(teamId, userId, auditable.action(), auditable.entityType(), entityId, details);
    }

    private UUID resolveUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getPrincipal() == null) return null;
        try {
            return (UUID) auth.getPrincipal();
        } catch (ClassCastException e) {
            return null;
        }
    }

    private UUID extractTeamId(JoinPoint jp, MethodSignature sig) {
        String[] names = sig.getParameterNames();
        Object[] args = jp.getArgs();
        for (int i = 0; i < names.length; i++) {
            if ("teamId".equals(names[i]) && args[i] instanceof UUID uuid) return uuid;
        }
        return null;
    }

    private UUID extractEntityId(Object result) {
        if (result == null) return null;
        try {
            Method getId = result.getClass().getMethod("id");
            Object val = getId.invoke(result);
            if (val instanceof UUID uuid) return uuid;
        } catch (Exception ignored) {}
        return null;
    }
}
