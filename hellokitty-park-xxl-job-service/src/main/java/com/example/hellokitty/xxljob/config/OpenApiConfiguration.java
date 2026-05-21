package com.example.hellokitty.xxljob.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * XXL-JOB 服务 Swagger 文档配置。
 */
@Configuration(proxyBeanMethods = false)
public class OpenApiConfiguration {

    /**
     * 定义调度服务接口文档基础信息。
     */
    @Bean
    public OpenAPI xxlJobOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("HelloKitty 乐园 XXL-JOB API")
                        .description("调度服务内部接口，支持状态查询和节假日定时/手动同步。")
                        .version("0.1.0"))
                .servers(List.of(new Server()
                        .url("http://localhost:8087")
                        .description("本地 XXL-JOB 服务")));
    }
}
