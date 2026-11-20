package com.hallmess;

import org.springframework.boot.SpringApplication;

public class TestHallmessApplication {

	public static void main(String[] args) {
		SpringApplication.from(HallmessApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
