package dev.pedidos.archivo;

import java.util.List;
import java.util.Locale;

/** Elige cómo leer el archivo según su extensión. */
final class LectorHoja {

	private LectorHoja() {
	}

	static List<Fila> leer(String nombreArchivo, byte[] contenido) {
		String nombre = nombreArchivo == null ? "" : nombreArchivo.toLowerCase(Locale.ROOT);
		if (!nombre.endsWith(".csv") && !nombre.endsWith(".xlsx")) {
			throw new FormatoNoSoportadoException();
		}
		if (contenido.length == 0) {
			throw new ArchivoInvalidoException("El archivo está vacío.");
		}
		return nombre.endsWith(".csv") ? LectorCsv.leer(contenido) : LectorExcel.leer(contenido);
	}
}
