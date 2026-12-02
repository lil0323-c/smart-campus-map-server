package com.foxl0323.smartcampus.security;

import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

@Aspect
@Component
@RequiredArgsConstructor
public class AuthAspect {

    private final CurrentUserProvider currentUserProvider;

    @Around("@within(com.foxl0323.smartcampus.security.annotation.RequireAuth)"
        + " || @annotation(com.foxl0323.smartcampus.security.annotation.RequireAuth)")
    public Object requireAuth(ProceedingJoinPoint joinPoint) throws Throwable {
        currentUserProvider.currentUser();
        return joinPoint.proceed();
    }

    @Around("@within(com.foxl0323.smartcampus.security.annotation.RequireAdmin)"
        + " || @annotation(com.foxl0323.smartcampus.security.annotation.RequireAdmin)")
    public Object requireAdmin(ProceedingJoinPoint joinPoint) throws Throwable {
        currentUserProvider.requireAdmin();
        return joinPoint.proceed();
    }
}
