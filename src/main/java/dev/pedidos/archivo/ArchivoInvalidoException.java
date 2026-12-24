package dev.pedidos.archivo;

import java.util.List;

/** El archivo se recibió, pero su contenido no permite calcular un pedido. */
public class ArchivoInvalidoException extends RuntimeException {

	private final transient List<ErrorArchivo> errores;

	public ArchivoInvalidoException(String mensaje) {
		this(mensaje, List.of());
	}

	public ArchivoInvalidoException(String mensaje, List<ErrorArchivo> errores) {
		super(mensaje);
		this.errores = List.copyOf(errores);
	}

	public List<ErrorArchivo> errores() {
		return errores;
	}
}
