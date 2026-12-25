package dev.pedidos.web;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class FormularioVenta {

	@NotNull
	private UUID clave;
	@NotNull
	private BigDecimal totalVisto;
	private Map<Long, @NotNull @Min(1) @Max(VentaEnCurso.MAX_CANTIDAD) Integer> cantidades = new LinkedHashMap<>();

	public UUID getClave() {
		return clave;
	}

	public void setClave(UUID clave) {
		this.clave = clave;
	}

	public BigDecimal getTotalVisto() {
		return totalVisto;
	}

	public void setTotalVisto(BigDecimal totalVisto) {
		this.totalVisto = totalVisto;
	}

	public Map<Long, Integer> getCantidades() {
		return cantidades;
	}

	public void setCantidades(Map<Long, Integer> cantidades) {
		this.cantidades = cantidades;
	}
}
