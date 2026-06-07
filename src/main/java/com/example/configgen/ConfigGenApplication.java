package com.example.configgen;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.example.configgen.mapper")
public class ConfigGenApplication {
    public static void main(String[] args) {
        SpringApplication.run(ConfigGenApplication.class, args);
    }
}
