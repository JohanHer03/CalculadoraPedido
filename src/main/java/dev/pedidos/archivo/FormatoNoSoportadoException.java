package dev.pedidos.archivo;

public class FormatoNoSoportadoException extends RuntimeException {

	public FormatoNoSoportadoException() {
		super("El archivo debe ser .csv o .xlsx.");
	}
}
