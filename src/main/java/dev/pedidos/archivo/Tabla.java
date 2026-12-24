package dev.pedidos.archivo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Hoja con encabezados. Junta los errores de todas las filas para que se corrijan de una sola vez. */
final class Tabla {

	static final int MAXIMO_ERRORES = 50;

	private static final int DECIMALES = 3;
	private static final int TEXTO_MAXIMO = 120;
	private static final BigDecimal CANTIDAD_MAXIMA = new BigDecimal("999999999");
	private static final Pattern NUMERO = Pattern.compile("-?\\d{1,12}([.,]\\d{1,12})?");
	/** "1,200" puede ser mil doscientos o uno punto dos: se rechaza en vez de adivinar. */
	private static final Pattern MILES = Pattern.compile("-?[1-9]\\d{0,2}([.,]\\d{3})+([.,]\\d+)?");

	record Columna(String nombre, Set<String> alias) {
	}

	private final Map<Columna, Integer> posiciones;
	private final List<Registro> registros;
	private final List<ErrorArchivo> errores = new ArrayList<>();

	private Tabla(Map<Columna, Integer> posiciones, List<Fila> datos) {
		this.posiciones = posiciones;
		this.registros = datos.stream().map(Registro::new).toList();
	}

	static Tabla de(List<Fila> hoja, List<Columna> columnas, int maximoProductos) {
		List<Fila> filas = hoja.stream().filter(fila -> !fila.vacia()).toList();
		if (filas.isEmpty()) {
			throw new ArchivoInvalidoException("El archivo está vacío.");
		}
		Map<Columna, Integer> posiciones = ubicar(columnas, filas.getFirst());
		List<Fila> datos = filas.subList(1, filas.size());
		if (datos.isEmpty()) {
			throw new ArchivoInvalidoException("El archivo solo tiene encabezados. Agrega al menos un producto.");
		}
		if (datos.size() > maximoProductos) {
			throw new ArchivoInvalidoException("El archivo tiene %d productos y el máximo es %d."
					.formatted(datos.size(), maximoProductos));
		}
		return new Tabla(posiciones, datos);
	}

	List<Registro> registros() {
		return registros;
	}

	/** Se llama después de leer todas las filas. */
	void comprobarErrores() {
		if (errores.isEmpty()) {
			return;
		}
		String resumen = errores.size() == 1
				? "Hay 1 dato por corregir en el archivo."
				: "Hay %d datos por corregir en el archivo.".formatted(errores.size());
		if (errores.size() > MAXIMO_ERRORES) {
			resumen += " Se muestran los primeros %d.".formatted(MAXIMO_ERRORES);
		}
		throw new ArchivoInvalidoException(resumen, errores.stream().limit(MAXIMO_ERRORES).toList());
	}

	private static Map<Columna, Integer> ubicar(List<Columna> columnas, Fila encabezado) {
		Map<Columna, Integer> posiciones = new HashMap<>();
		for (int posicion = 0; posicion < encabezado.celdas().size(); posicion++) {
			String titulo = normalizar(encabezado.celda(posicion).texto());
			for (Columna columna : columnas) {
				if (columna.alias().contains(titulo) && posiciones.putIfAbsent(columna, posicion) != null) {
					throw new ArchivoInvalidoException("Hay más de una columna para «%s». Deja solo una."
							.formatted(columna.nombre()));
				}
			}
		}
		if (posiciones.size() < columnas.size()) {
			String faltantes = columnas.stream()
					.filter(columna -> !posiciones.containsKey(columna))
					.map(Columna::nombre)
					.collect(Collectors.joining(", "));
			String todas = columnas.stream().map(Columna::nombre).collect(Collectors.joining(", "));
			throw new ArchivoInvalidoException("Faltan columnas en la primera fila: %s. Se necesitan: %s."
					.formatted(faltantes, todas));
		}
		return posiciones;
	}

	private static String normalizar(String titulo) {
		return Normalizer.normalize(titulo, Normalizer.Form.NFD)
				.replaceAll("\\p{M}", "")
				.strip()
				.toLowerCase(Locale.ROOT);
	}

	/** Fila de datos. Cada lectura devuelve el valor o anota el error; {@link #valido()} dice si se puede usar. */
	final class Registro {

		private final Fila fila;
		private boolean valido = true;

		private Registro(Fila fila) {
			this.fila = fila;
		}

		int numeroFila() {
			return fila.numero();
		}

		boolean valido() {
			return valido;
		}

		String texto(Columna columna) {
			String texto = celda(columna).texto();
			if (texto.isEmpty()) {
				error("Falta el dato de «%s».".formatted(columna.nombre()));
			}
			else if (texto.length() > TEXTO_MAXIMO) {
				error("«%s» tiene más de %d caracteres.".formatted(columna.nombre(), TEXTO_MAXIMO));
			}
			return texto;
		}

		/** Cantidad mayor o igual a cero, o nulo si hubo un error. */
		BigDecimal cantidad(Columna columna) {
			BigDecimal cantidad = celda(columna).numero();
			if (cantidad == null) {
				cantidad = interpretar(columna, texto(columna));
			}
			if (cantidad == null) {
				return null;
			}
			if (cantidad.signum() < 0) {
				error("«%s» no puede ser negativo.".formatted(columna.nombre()));
				return null;
			}
			if (cantidad.compareTo(CANTIDAD_MAXIMA) > 0) {
				error("«%s» es demasiado grande.".formatted(columna.nombre()));
				return null;
			}
			// Quita el ruido binario de Excel (30.000000000000004), que al redondear hacia arriba pediría una unidad de más.
			BigDecimal limpia = cantidad.setScale(DECIMALES, RoundingMode.HALF_UP).stripTrailingZeros();
			// stripTrailingZeros convierte 140 en 1.4E+2, y así saldría en el JSON.
			return limpia.setScale(Math.max(0, limpia.scale()));
		}

		/** Unidades completas; cero si hubo un error. */
		int unidades(Columna columna) {
			BigDecimal cantidad = cantidad(columna);
			if (cantidad == null) {
				return 0;
			}
			if (cantidad.scale() > 0) {
				error("«%s» debe ser un número entero.".formatted(columna.nombre()));
				return 0;
			}
			return cantidad.intValueExact();
		}

		void error(String mensaje) {
			valido = false;
			errores.add(new ErrorArchivo(fila.numero(), mensaje));
		}

		private BigDecimal interpretar(Columna columna, String texto) {
			if (texto.isEmpty()) {
				return null;
			}
			if (MILES.matcher(texto).matches()) {
				error("«%s» en «%s» es ambiguo. Escribe el número sin separador de miles.".formatted(texto, columna.nombre()));
				return null;
			}
			if (!NUMERO.matcher(texto).matches()) {
				error("«%s» en «%s» no es un número.".formatted(texto, columna.nombre()));
				return null;
			}
			return new BigDecimal(texto.replace(',', '.'));
		}

		private Fila.Celda celda(Columna columna) {
			return fila.celda(posiciones.get(columna));
		}
	}
}
