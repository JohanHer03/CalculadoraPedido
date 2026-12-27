package dev.pedidos.web;

import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class FormularioRecepcion {

	private Map<Long, @NotNull @Min(0) @Max(999_999) Integer> recibidas = new LinkedHashMap<>();

	public Map<Long, Integer> getRecibidas() {
		return recibidas;
	}

	public void setRecibidas(Map<Long, Integer> recibidas) {
		this.recibidas = recibidas;
	}
}
