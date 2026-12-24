package dev.pedidos.calculo;

import java.math.BigDecimal;

/**
 * @param ventas unidades vendidas en todo el periodo del reporte
 * @param stock  unidades disponibles hoy
 */
public record Producto(String codigo, String nombre, BigDecimal ventas, BigDecimal stock) {

	public Producto {
		if (ventas.signum() < 0 || stock.signum() < 0) {
			throw new IllegalArgumentException("Las ventas y el stock no pueden ser negativos");
		}
	}
}
