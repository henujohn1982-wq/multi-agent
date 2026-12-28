package com.item.platform.multiagent;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot 应用入口。
 */
@SpringBootApplication
public class MainApplication {

    /**
     * 启动多智能体示例应用。
     *
     * @param args 启动参数
     */
    public static void main(String[] args) {
        SpringApplication.run(MainApplication.class, args);
    }
}
