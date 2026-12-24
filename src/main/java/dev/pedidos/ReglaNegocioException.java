package dev.pedidos;

/** La operación es válida en forma, pero una regla del negocio la impide. El mensaje es para el usuario. */
public class ReglaNegocioException extends RuntimeException {

	public ReglaNegocioException(String mensaje) {
		super(mensaje);
	}
}
