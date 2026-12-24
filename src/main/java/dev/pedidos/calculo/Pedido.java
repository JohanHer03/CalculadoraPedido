package dev.pedidos.calculo;

import java.util.List;

/** Pedido sugerido. Las líneas conservan el orden de los productos recibidos. */
public record Pedido(Parametros parametros, Resumen resumen, List<LineaPedido> lineas) {

	public record Resumen(int productos, int productosPorPedir, long unidadesPorPedir) {
	}

	static Pedido de(Parametros parametros, List<LineaPedido> lineas) {
		int porPedir = (int) lineas.stream().filter(linea -> linea.cantidad() > 0).count();
		long unidades = lineas.stream().mapToLong(LineaPedido::cantidad).sum();
		return new Pedido(parametros, new Resumen(lineas.size(), porPedir, unidades), List.copyOf(lineas));
	}
}
