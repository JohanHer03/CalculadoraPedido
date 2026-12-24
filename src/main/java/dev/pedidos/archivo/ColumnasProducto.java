package dev.pedidos.archivo;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Columnas comunes a todos los archivos de productos, y la regla de que un código no se repite. */
final class ColumnasProducto {

	static final Tabla.Columna CODIGO = new Tabla.Columna("codigo", Set.of("codigo", "sku", "clave"));
	static final Tabla.Columna PRODUCTO = new Tabla.Columna("producto", Set.of("producto", "descripcion", "nombre", "articulo"));

	private final Map<String, Integer> filaPorCodigo = new HashMap<>();

	void comprobarUnico(Tabla.Registro registro, String codigo) {
		if (codigo.isEmpty()) {
			return;
		}
		Integer filaAnterior = filaPorCodigo.putIfAbsent(codigo.toUpperCase(Locale.ROOT), registro.numeroFila());
		if (filaAnterior != null) {
			registro.error("El código %s ya aparece en la fila %d.".formatted(codigo, filaAnterior));
		}
	}
}
