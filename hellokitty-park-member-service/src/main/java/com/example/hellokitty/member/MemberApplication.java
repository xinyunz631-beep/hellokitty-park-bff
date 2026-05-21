package com.example.hellokitty.member;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 会员服务独立启动入口。
 */
@SpringBootApplication(scanBasePackages = "com.example.hellokitty")
public class MemberApplication {

    public static void main(String[] args) {
        SpringApplication.run(MemberApplication.class, args);
    }
}
