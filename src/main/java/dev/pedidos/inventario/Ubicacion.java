package dev.pedidos.inventario;

public enum Ubicacion {
	TIENDA("Tienda"),
	BODEGA("Bodega");

	private final String titulo;

	Ubicacion(String titulo) {
		this.titulo = titulo;
	}

	public String getTitulo() {
		return titulo;
	}
}
