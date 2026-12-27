package dev.pedidos.web;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class FormularioPedido {

	@NotNull
	private UUID clave;
	private long ultimoPedido;
	private Map<Long, @Min(0) @Max(999_999) Integer> cantidades = new LinkedHashMap<>();

	public UUID getClave() {
		return clave;
	}

	public void setClave(UUID clave) {
		this.clave = clave;
	}

	public long getUltimoPedido() {
		return ultimoPedido;
	}

	public void setUltimoPedido(long ultimoPedido) {
		this.ultimoPedido = ultimoPedido;
	}

	public Map<Long, Integer> getCantidades() {
		return cantidades;
	}

	public void setCantidades(Map<Long, Integer> cantidades) {
		this.cantidades = cantidades;
	}
}
