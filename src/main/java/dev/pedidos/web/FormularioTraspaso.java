package dev.pedidos.web;

import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public class FormularioTraspaso {

	private Map<Long, @Min(0) @Max(999_999) Integer> cantidades = new LinkedHashMap<>();
	private Map<Long, Integer> bodegaVista = new LinkedHashMap<>();

	public Map<Long, Integer> getCantidades() {
		return cantidades;
	}

	public void setCantidades(Map<Long, Integer> cantidades) {
		this.cantidades = cantidades;
	}

	public Map<Long, Integer> getBodegaVista() {
		return bodegaVista;
	}

	public void setBodegaVista(Map<Long, Integer> bodegaVista) {
		this.bodegaVista = bodegaVista;
	}
}
