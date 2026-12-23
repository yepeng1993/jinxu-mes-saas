package com.jinxu.mes;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 金序 MES 启动类
 */
@SpringBootApplication(scanBasePackages = "com.jinxu.mes")
@MapperScan({"com.jinxu.mes.mapper", "com.jinxu.mes.agent.mapper"})
@EnableScheduling
@EnableAsync
public class JinxuMesApplication {

    public static void main(String[] args) {
        SpringApplication.run(JinxuMesApplication.class, args);
        System.out.println("""
                
                ========================================================
                   金序 MES V1.0（五金钣金加工行业版）启动成功
                   接口文档: http://localhost:8080/api/swagger-ui.html
                   SaaS模式: %s
                ========================================================
                """.formatted(
                System.getProperty("SAAS_MODE", System.getenv().getOrDefault("SAAS_MODE", "false"))
        ));
    }
}
