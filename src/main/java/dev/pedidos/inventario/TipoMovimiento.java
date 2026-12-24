package dev.pedidos.inventario;

public enum TipoMovimiento {
	CARGA_INICIAL("Carga inicial"),
	AJUSTE("Ajuste por conteo");

	private final String titulo;

	TipoMovimiento(String titulo) {
		this.titulo = titulo;
	}

	public String getTitulo() {
		return titulo;
	}
}
