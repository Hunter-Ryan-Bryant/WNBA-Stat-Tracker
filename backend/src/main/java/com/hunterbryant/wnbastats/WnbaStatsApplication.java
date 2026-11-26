package com.hunterbryant.wnbastats;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class WnbaStatsApplication {

	public static void main(String[] args) {
		SpringApplication.run(WnbaStatsApplication.class, args);
	}

}
