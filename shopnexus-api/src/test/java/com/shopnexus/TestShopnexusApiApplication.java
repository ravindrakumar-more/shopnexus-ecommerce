package com.shopnexus;

import org.springframework.boot.SpringApplication;

/** Run the API locally against throw-away containers: {@code ./mvnw spring-boot:test-run}. */
public class TestShopnexusApiApplication {

    public static void main(String[] args) {
        SpringApplication.from(ShopnexusApiApplication::main).with(TestcontainersConfig.class)
                .withAdditionalProfiles("local-auth").run(args);
    }
}
