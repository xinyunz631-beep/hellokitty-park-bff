package com.example.hellokitty.member;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 会员服务独立启动入口。
 */
@SpringBootApplication(scanBasePackages = "com.example.hellokitty")
@MapperScan("com.example.hellokitty.member.mapper")
@EnableScheduling
public class MemberApplication {

    public static void main(String[] args) {
        SpringApplication.run(MemberApplication.class, args);
    }
}
