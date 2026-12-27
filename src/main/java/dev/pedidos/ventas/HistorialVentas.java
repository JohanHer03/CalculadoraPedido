package dev.pedidos.ventas;

import java.util.Map;

/**
 * Unidades vendidas por producto en los últimos días completos.
 *
 * @param dias días que abarca; cero si la primera venta es de hoy o no hay ventas
 */
public record HistorialVentas(int dias, Map<Long, Long> unidadesPorProducto) {

	public long unidades(long idProducto) {
		return unidadesPorProducto.getOrDefault(idProducto, 0L);
	}
}
