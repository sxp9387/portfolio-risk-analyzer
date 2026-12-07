package dev.sumitpaudel.risk;

import org.springframework.boot.SpringApplication;

public class TestPortfolioRiskAnalyzerApplication {

	public static void main(String[] args) {
		SpringApplication.from(PortfolioRiskAnalyzerApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
