package dev.pedidos.web;

import dev.pedidos.reposicion.Ciclo;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class FormularioCiclo {

	@NotNull(message = "Escribe un número entero, de 1 a 60.")
	@Min(value = 1, message = "Escribe un número entero, de 1 a 60.")
	@Max(value = 60, message = "Escribe un número entero, de 1 a 60.")
	private Integer diasCobertura;
	@NotNull(message = "Escribe un número entero, de 0 a 60.")
	@Min(value = 0, message = "Escribe un número entero, de 0 a 60.")
	@Max(value = 60, message = "Escribe un número entero, de 0 a 60.")
	private Integer diasEntrega;
	@NotNull(message = "Escribe un número entero, de 0 a 60.")
	@Min(value = 0, message = "Escribe un número entero, de 0 a 60.")
	@Max(value = 60, message = "Escribe un número entero, de 0 a 60.")
	private Integer diasSeguridad;

	static FormularioCiclo de(Ciclo ciclo) {
		FormularioCiclo formulario = new FormularioCiclo();
		formulario.setDiasCobertura(ciclo.getDiasCobertura());
		formulario.setDiasEntrega(ciclo.getDiasEntrega());
		formulario.setDiasSeguridad(ciclo.getDiasSeguridad());
		return formulario;
	}

	public Integer getDiasCobertura() {
		return diasCobertura;
	}

	public void setDiasCobertura(Integer diasCobertura) {
		this.diasCobertura = diasCobertura;
	}

	public Integer getDiasEntrega() {
		return diasEntrega;
	}

	public void setDiasEntrega(Integer diasEntrega) {
		this.diasEntrega = diasEntrega;
	}

	public Integer getDiasSeguridad() {
		return diasSeguridad;
	}

	public void setDiasSeguridad(Integer diasSeguridad) {
		this.diasSeguridad = diasSeguridad;
	}
}
