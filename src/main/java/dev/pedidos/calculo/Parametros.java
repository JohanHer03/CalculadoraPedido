package dev.pedidos.calculo;

/**
 * @param diasVenta     días que abarcan las ventas del reporte
 * @param diasCobertura días entre un pedido y el siguiente
 * @param diasEntrega   días que tarda en llegar el pedido
 * @param diasSeguridad días de venta que se guardan como stock de seguridad
 */
public record Parametros(int diasVenta, int diasCobertura, int diasEntrega, int diasSeguridad) {

	public Parametros {
		if (diasVenta < 1 || diasCobertura < 1 || diasEntrega < 0 || diasSeguridad < 0) {
			throw new IllegalArgumentException("Los días de venta y cobertura deben ser al menos 1, y los de entrega y seguridad al menos 0");
		}
	}

	/**
	 * El stock de hoy más este pedido deben durar hasta que llegue el <em>siguiente</em> pedido. Si se pide los
	 * lunes y entregan los miércoles, son 7 + 2 días: del lunes al miércoles de la otra semana.
	 */
	public int diasObjetivo() {
		return diasCobertura + diasEntrega + diasSeguridad;
	}
}
