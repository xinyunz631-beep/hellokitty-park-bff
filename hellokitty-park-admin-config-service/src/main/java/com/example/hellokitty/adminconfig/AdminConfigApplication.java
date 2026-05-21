package com.example.hellokitty.adminconfig;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 后台配置服务的独立启动入口。
 *
 * <p>该服务单独打包、单独部署，对外暴露后台配置 HTTP 接口，
 * 不再作为 BFF 的本地 jar 依赖被注入。</p>
 */
@SpringBootApplication(scanBasePackages = "com.example.hellokitty")
@MapperScan("com.example.hellokitty.adminconfig.mapper")
public class AdminConfigApplication {

    public static void main(String[] args) {
        SpringApplication.run(AdminConfigApplication.class, args);
    }
}
