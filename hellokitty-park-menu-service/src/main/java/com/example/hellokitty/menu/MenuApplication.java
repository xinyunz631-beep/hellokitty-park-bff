package com.example.hellokitty.menu;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 菜单服务独立启动入口。
 */
@SpringBootApplication(scanBasePackages = "com.example.hellokitty")
@MapperScan("com.example.hellokitty.menu.mapper")
public class MenuApplication {

    public static void main(String[] args) {
        SpringApplication.run(MenuApplication.class, args);
    }
}
