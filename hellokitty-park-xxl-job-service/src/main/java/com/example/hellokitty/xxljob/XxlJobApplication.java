package com.example.hellokitty.xxljob;

import com.example.hellokitty.xxljob.config.HolidaySyncProperties;
import com.example.hellokitty.xxljob.config.InventoryReplenishmentProperties;
import com.example.hellokitty.xxljob.config.OrderAutoTicketRefundProperties;
import com.example.hellokitty.xxljob.config.OrderZhiyoubaoStatusSyncProperties;
import com.example.hellokitty.xxljob.config.ShendaMallInventorySyncProperties;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * XXL-JOB 服务独立启动入口。
 */
@SpringBootApplication(scanBasePackages = "com.example.hellokitty")
@MapperScan("com.example.hellokitty.xxljob.mapper")
@EnableConfigurationProperties({
        HolidaySyncProperties.class,
        InventoryReplenishmentProperties.class,
        OrderAutoTicketRefundProperties.class,
        OrderZhiyoubaoStatusSyncProperties.class,
        ShendaMallInventorySyncProperties.class
})
public class XxlJobApplication {

    public static void main(String[] args) {
        SpringApplication.run(XxlJobApplication.class, args);
    }
}
