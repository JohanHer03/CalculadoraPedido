package dev.pedidos.archivo;

import java.math.BigDecimal;
import java.util.List;

/** Fila de una hoja, sin importar si vino de CSV o de Excel. */
record Fila(int numero, List<Celda> celdas) {

	Celda celda(int columna) {
		return columna < celdas.size() ? celdas.get(columna) : Celda.VACIA;
	}

	boolean vacia() {
		return celdas.stream().allMatch(celda -> celda.texto().isEmpty());
	}

	/** @param numero valor numérico cuando el formato de origen lo conoce (Excel); nulo si solo hay texto */
	record Celda(String texto, BigDecimal numero) {

		static final Celda VACIA = new Celda("", null);

		static Celda deTexto(String texto) {
			return new Celda(texto.strip(), null);
		}
	}
}
