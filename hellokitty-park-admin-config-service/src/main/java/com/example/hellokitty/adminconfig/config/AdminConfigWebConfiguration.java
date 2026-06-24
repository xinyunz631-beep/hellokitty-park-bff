package com.example.hellokitty.adminconfig.config;

import com.example.hellokitty.adminconfig.audit.AdminOperationAuditInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 后台配置服务 Web MVC 扩展配置。
 */
@Configuration(proxyBeanMethods = false)
public class AdminConfigWebConfiguration implements WebMvcConfigurer {

    private final AdminOperationAuditInterceptor adminOperationAuditInterceptor;

    public AdminConfigWebConfiguration(AdminOperationAuditInterceptor adminOperationAuditInterceptor) {
        this.adminOperationAuditInterceptor = adminOperationAuditInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(adminOperationAuditInterceptor)
                .addPathPatterns("/api/admin-config/**");
    }
}
