package com.zunzuntodo;

import org.springframework.boot.SpringApplication;

/**
 * Runs the application with a throwaway PostgreSQL container instead of the
 * docker-compose database. Useful when Docker is running but the compose stack
 * is not.
 */
public class TestZunZunToDoApplication {

    public static void main(String[] args) {
        SpringApplication.from(ZunZunToDoApplication::main).with(TestcontainersConfiguration.class).run(args);
    }

}
