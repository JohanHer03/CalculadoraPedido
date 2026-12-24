package dev.pedidos;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@OpenAPIDefinition(info = @Info(
		title = "Calculadora de pedidos",
		version = "v1",
		description = "Calcula cuánto pedir de cada producto según sus ventas y su stock."))
public class CalculadoraPedidoApplication {

	public static void main(String[] args) {
		SpringApplication.run(CalculadoraPedidoApplication.class, args);
	}
}
