package com.zunzuntodo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ZunZunToDoApplication {

    public static void main(String[] args) {
        SpringApplication.run(ZunZunToDoApplication.class, args);
    }

}
