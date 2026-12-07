package com.shopnexus;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.modulith.Modulithic;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * ShopNexus — a modular monolith. Each top-level package below {@code com.shopnexus} is a Spring Modulith
 * application module with its own schema, public API (types in the module's base package) and internals
 * (sub-packages). Module boundaries are verified by {@code ModularityTests}.
 */
@Modulithic(systemName = "ShopNexus", sharedModules = "shared")
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class ShopnexusApiApplication {

	public static void main(String[] args) {
		SpringApplication.run(ShopnexusApiApplication.class, args);
	}
}
