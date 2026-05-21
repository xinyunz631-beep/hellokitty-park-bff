package com.example.hellokitty.bff.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.parameters.HeaderParameter;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 单一 BFF HTTP 边界的 Swagger/OpenAPI 文档配置。
 */
@Configuration(proxyBeanMethods = false)
public class OpenApiConfiguration {

    /**
     * 定义 Swagger UI 和 OpenAPI JSON 中展示的接口元信息。
     */
    @Bean
    public OpenAPI hellokittyParkOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("HelloKitty 乐园 BFF API")
                        .description("面向小程序和后台前端的 BFF 接口，统一处理登录、鉴权、签名和内部服务聚合。")
                        .version("0.1.0")
                        .license(new License().name("内部系统")))
                .components(new Components()
                        .addSecuritySchemes("bearerAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }

    /**
     * 为每个 HTTP 接口补充链路追踪和签名请求头说明。
     */
    @Bean
    public OperationCustomizer securityHeaderCustomizer() {
        return (operation, handlerMethod) -> {
            operation.addParametersItem(header("X-Trace-Id", "链路追踪 ID，不传时 BFF 自动生成。"));
            operation.addParametersItem(header("X-Timestamp", "签名时间戳，毫秒级 Unix 时间，高风险写接口必传。"));
            operation.addParametersItem(header("X-Nonce", "签名随机串，高风险写接口必传，服务端会用 Redis 防重放。"));
            operation.addParametersItem(header("X-Body-Sha256", "请求体 SHA-256 小写十六进制摘要，高风险写接口必传。"));
            operation.addParametersItem(header("X-Signature", "HMAC-SHA256 签名，高风险写接口必传。"));
            return operation;
        };
    }

    private HeaderParameter header(String name, String description) {
        HeaderParameter parameter = new HeaderParameter();
        parameter.setName(name);
        parameter.setDescription(description);
        parameter.setRequired(false);
        return parameter;
    }
}
