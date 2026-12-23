package com.agri.ticket;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * 启动类。
 * @SpringBootApplication 是三个注解的组合：
 *   1. @SpringBootConfiguration —— 声明这是配置类
 *   2. @EnableAutoConfiguration —— 根据 classpath 上的依赖自动装配（有 web starter 就启 Tomcat + MVC）
 *   3. @ComponentScan —— 扫描本包及子包下的 @Component / @Controller / @Service / @Mapper
 * 所以启动类必须放在最外层包里，否则下层代码扫描不到。
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class AgriTicketApplication {

    public static void main(String[] args) {
        SpringApplication.run(AgriTicketApplication.class, args);
    }
}
