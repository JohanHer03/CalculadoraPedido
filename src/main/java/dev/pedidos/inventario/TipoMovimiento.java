package dev.pedidos.inventario;

public enum TipoMovimiento {
	CARGA_INICIAL("Carga inicial"),
	AJUSTE("Ajuste por conteo"),
	VENTA("Venta"),
	RECEPCION("Recepción de pedido"),
	TRASPASO("Traspaso a tienda"),
	CANCELACION("Venta cancelada");

	private final String titulo;

	TipoMovimiento(String titulo) {
		this.titulo = titulo;
	}

	public String getTitulo() {
		return titulo;
	}
}
