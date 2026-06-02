package com.ecommerce.common.aspect;

import com.ecommerce.common.annotation.AdminOnly;
import com.ecommerce.common.exception.BizException;
import com.ecommerce.security.SecurityUserDetails;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;

@Slf4j
@Aspect
@Component
public class AdminAspect {

    @Before("@annotation(com.ecommerce.common.annotation.AdminOnly)")
    public void checkAdmin(JoinPoint joinPoint) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()) {
            log.warn("未登录用户尝试访问管理员接口");
            throw new BizException(401, "请先登录");
        }

        Object principal = authentication.getPrincipal();
        if (!(principal instanceof SecurityUserDetails userDetails)) {
            log.warn("非 SecurityUserDetails principal 尝试访问管理员接口: {}", principal.getClass());
            throw new BizException(403, "无管理员权限");
        }

        if (!"ADMIN".equals(userDetails.getRole())) {
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            Method method = signature.getMethod();
            log.warn("用户[userId={}, role={}]尝试访问管理员接口: {}",
                    userDetails.getUserId(), userDetails.getRole(), method.getName());
            throw new BizException(403, "无管理员权限");
        }
    }
}
