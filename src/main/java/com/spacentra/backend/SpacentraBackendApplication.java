package com.spacentra.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * SpacentraBackendApplication — Application Entry Point
 *
 * @SpringBootApplication is a shortcut for three annotations:
 *   1. @Configuration      — marks this class as a source of bean definitions
 *   2. @EnableAutoConfiguration — tells Spring Boot to auto-configure based on the classpath
 *   3. @ComponentScan      — scans this package and sub-packages for Spring components
 *
 * SpringApplication.run() bootstraps the embedded Tomcat server,
 * wires all beans, and starts listening on port 8080.
 */
@SpringBootApplication
public class SpacentraBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(SpacentraBackendApplication.class, args);
    }
}
