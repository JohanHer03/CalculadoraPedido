package dev.pedidos.ventas;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import dev.pedidos.inventario.Existencia;

/** Lo que costaría la venta con los precios y saldos de este momento. */
public record Cotizacion(List<Linea> lineas, BigDecimal total) {

	/** @param cantidades unidades por producto, en el orden en que se muestran */
	static Cotizacion de(Collection<Existencia> existencias, Map<Long, Integer> cantidades) {
		Map<Long, Existencia> porProducto = existencias.stream()
				.collect(Collectors.toMap(existencia -> existencia.getProducto().getId(), Function.identity()));
		List<Linea> lineas = cantidades.entrySet().stream()
				.map(pedida -> new Linea(porProducto.get(pedida.getKey()), pedida.getValue()))
				.toList();
		return new Cotizacion(lineas, lineas.stream().map(Linea::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add));
	}

	public int unidades() {
		return lineas.stream().mapToInt(Linea::cantidad).sum();
	}

	public record Linea(Existencia existencia, int cantidad) {

		public BigDecimal subtotal() {
			return existencia.getProducto().getPrecio().multiply(BigDecimal.valueOf(cantidad));
		}

		/** Por qué no se puede vender, o {@code null} si se puede. */
		public String problema() {
			if (!existencia.getProducto().isActivo()) {
				return "Ya no está a la venta.";
			}
			if (cantidad > existencia.getTienda()) {
				return existencia.getTienda() == 0 ? "No quedan en tienda."
						: "Solo hay %d en tienda.".formatted(existencia.getTienda());
			}
			return null;
		}
	}
}
