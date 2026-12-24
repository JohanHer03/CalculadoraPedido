package dev.pedidos.archivo;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

/** Lee los CSV que exporta Excel: separados por coma, punto y coma o tabulador, en UTF-8 o Windows-1252. */
final class LectorCsv {

	private static final char[] SEPARADORES = { ',', ';', '\t' };

	private LectorCsv() {
	}

	static List<Fila> leer(byte[] contenido) {
		String texto = decodificar(contenido);
		CSVFormat formato = CSVFormat.DEFAULT.builder()
				.setDelimiter(detectarSeparador(texto))
				.setIgnoreEmptyLines(false)
				.get();
		try (CSVParser parser = CSVParser.parse(new StringReader(texto), formato)) {
			List<Fila> filas = new ArrayList<>();
			for (CSVRecord registro : parser) {
				filas.add(new Fila((int) registro.getRecordNumber(), registro.stream().map(Fila.Celda::deTexto).toList()));
			}
			return filas;
		}
		catch (IOException | UncheckedIOException ex) {
			throw new ArchivoInvalidoException("No se pudo leer el CSV. Revisa que las comillas estén bien cerradas.");
		}
	}

	private static String decodificar(byte[] contenido) {
		String texto;
		try {
			texto = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(contenido)).toString();
		}
		catch (CharacterCodingException ex) {
			texto = new String(contenido, Charset.forName("windows-1252"));
		}
		return texto.startsWith("\uFEFF") ? texto.substring(1) : texto;
	}

	private static char detectarSeparador(String texto) {
		String encabezado = texto.lines().filter(linea -> !linea.isBlank()).findFirst().orElse("");
		char elegido = SEPARADORES[0];
		long maximo = 0;
		for (char separador : SEPARADORES) {
			long apariciones = encabezado.chars().filter(caracter -> caracter == separador).count();
			if (apariciones > maximo) {
				maximo = apariciones;
				elegido = separador;
			}
		}
		return elegido;
	}
}
