package dev.pedidos.usuarios;

public enum Rol {
	ADMIN("Administrador"),
	BODEGA("Bodega"),
	VENDEDOR("Vendedor");

	private final String titulo;

	Rol(String titulo) {
		this.titulo = titulo;
	}

	public String getTitulo() {
		return titulo;
	}
}
