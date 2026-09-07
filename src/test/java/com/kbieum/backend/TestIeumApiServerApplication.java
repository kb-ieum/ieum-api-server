package com.kbieum.backend;

import org.springframework.boot.SpringApplication;

public class TestIeumApiServerApplication {

    public static void main(String[] args) {
        SpringApplication.from(IeumApiServerApplication::main).with(TestcontainersConfiguration.class).run(args);
    }

}
