package com.foxl0323.smartcampus;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.foxl0323.smartcampus.mapper")
public class SmartCampusMapServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(SmartCampusMapServerApplication.class, args);
    }
}
