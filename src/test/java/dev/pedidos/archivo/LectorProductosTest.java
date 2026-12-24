package dev.pedidos.archivo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.assertj.core.api.Assertions.tuple;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import dev.pedidos.calculo.Producto;

class LectorProductosTest {

	private static final String ENCABEZADO = "codigo,producto,ventas,stock\n";

	private final LectorProductos lector = new LectorProductos();

	@Test
	void leeUnCsv() {
		assertThat(leerCsv(ENCABEZADO + "001,Arroz 1 kg,300,40\n"))
				.containsExactly(producto("001", "Arroz 1 kg", "300", "40"));
	}

	@Test
	void leeElCsvDeUnExcelEnEspanol() {
		String csv = "Código;Descripción;Ventas;Existencias\n1;Piña;12,5;3\n";

		assertThat(lector.leer("REPORTE.CSV", csv.getBytes(Charset.forName("windows-1252"))))
				.containsExactly(producto("1", "Piña", "12.5", "3"));
	}

	@Test
	void ignoraLaMarcaBomLasFilasVaciasYLasColumnasExtra() {
		assertThat(leerCsv("\uFEFFcodigo,marca,producto,ventas,stock\n\n1,X,Arroz,3,4\n,,,,\n"))
				.containsExactly(producto("1", "Arroz", "3", "4"));
	}

	@Test
	void juntaTodosLosErroresConSuFila() {
		ArchivoInvalidoException ex = errorCsv(ENCABEZADO
				+ "1,Arroz,300,40\n"
				+ "\n"
				+ "2,,abc,-4\n"
				+ "1,Frijol,5\n");

		assertThat(ex).hasMessage("Hay 5 datos por corregir en el archivo.");
		assertThat(ex.errores()).extracting(ErrorArchivo::fila, ErrorArchivo::mensaje).containsExactly(
				tuple(4, "Falta el dato de «producto»."),
				tuple(4, "«abc» en «ventas» no es un número."),
				tuple(4, "«stock» no puede ser negativo."),
				tuple(5, "Falta el dato de «stock»."),
				tuple(5, "El código 1 ya aparece en la fila 2."));
	}

	@ParameterizedTest
	@ValueSource(strings = { "\"1,200\"", "1.200", "\"1,200.50\"", "\"12,345,678\"" })
	void rechazaSeparadoresDeMilesEnVezDeAdivinar(String ventas) {
		assertThat(errorCsv(ENCABEZADO + "1,Arroz," + ventas + ",4\n").errores()).singleElement()
				.satisfies(error -> assertThat(error.mensaje()).contains("sin separador de miles"));
	}

	@ParameterizedTest
	@CsvSource({ "0.250, 0.25", "1200, 1200", "12.5, 12.5", "1.2005, 1.201" })
	void aceptaDecimales(String escrito, String esperado) {
		assertThat(leerCsv(ENCABEZADO + "1,Arroz," + escrito + ",4\n").getFirst().ventas())
				.isEqualByComparingTo(esperado);
	}

	@Test
	void limitaLosErroresMostrados() {
		String filas = IntStream.rangeClosed(1, 60).mapToObj(i -> i + ",Arroz,x,4").collect(Collectors.joining("\n"));

		ArchivoInvalidoException ex = errorCsv(ENCABEZADO + filas);

		assertThat(ex).hasMessage("Hay 60 datos por corregir en el archivo. Se muestran los primeros 50.");
		assertThat(ex.errores()).hasSize(50);
	}

	@Test
	void rechazaDemasiadosProductos() {
		String filas = IntStream.rangeClosed(1, LectorProductos.MAXIMO_PRODUCTOS + 1)
				.mapToObj(i -> i + ",Arroz,1,1").collect(Collectors.joining("\n"));

		assertThat(errorCsv(ENCABEZADO + filas)).hasMessageContaining("el máximo es 10000");
	}

	@Test
	void explicaLosProblemasDeEstructura() {
		assertThat(errorCsv("")).hasMessage("El archivo está vacío.");
		assertThat(errorCsv(ENCABEZADO)).hasMessageContaining("solo tiene encabezados");
		assertThat(errorCsv("codigo,producto\n1,Arroz\n")).hasMessageContaining("Faltan columnas en la primera fila: ventas, stock");
		assertThat(errorCsv("codigo,sku,producto,ventas,stock\n")).hasMessageContaining("más de una columna para «codigo»");
		assertThat(errorCsv(ENCABEZADO + "1,\"Arroz,3,4\n")).hasMessageContaining("comillas");
	}

	@Test
	void leeUnExcelConCodigosDeBarrasCerosALaIzquierdaYFormulas() throws IOException {
		byte[] excel = excel(hoja -> {
			agregarFila(hoja, 1, 7501000123456d, "Arroz", 1200.5, 40);
			agregarFila(hoja, 2, 42, "Frijol", 1.255, 0);
			CellStyle ceros = hoja.getWorkbook().createCellStyle();
			ceros.setDataFormat(hoja.getWorkbook().createDataFormat().getFormat("00000"));
			hoja.getRow(2).getCell(0).setCellStyle(ceros);
			hoja.getRow(2).getCell(3).setCellFormula("0.1+0.2");
			hoja.getWorkbook().getCreationHelper().createFormulaEvaluator().evaluateAll();
		});

		assertThat(lector.leer("reporte.xlsx", excel)).containsExactly(
				producto("7501000123456", "Arroz", "1200.5", "40"),
				producto("00042", "Frijol", "1.255", "0.3"));
	}

	@Test
	void rechazaUnExcelDanadoYOtrosFormatos() {
		byte[] basura = "no soy un excel".getBytes(StandardCharsets.UTF_8);

		assertThatExceptionOfType(ArchivoInvalidoException.class).isThrownBy(() -> lector.leer("a.xlsx", basura));
		assertThatExceptionOfType(FormatoNoSoportadoException.class).isThrownBy(() -> lector.leer("a.pdf", basura));
		assertThatExceptionOfType(FormatoNoSoportadoException.class).isThrownBy(() -> lector.leer(null, basura));
	}

	private List<Producto> leerCsv(String csv) {
		return lector.leer("reporte.csv", csv.getBytes(StandardCharsets.UTF_8));
	}

	private ArchivoInvalidoException errorCsv(String csv) {
		ArchivoInvalidoException ex = catchThrowableOfType(ArchivoInvalidoException.class, () -> leerCsv(csv));
		assertThat(ex).isNotNull();
		return ex;
	}

	private static Producto producto(String codigo, String nombre, String ventas, String stock) {
		return new Producto(codigo, nombre, new BigDecimal(ventas), new BigDecimal(stock));
	}

	private static byte[] excel(Consumer<XSSFSheet> contenido) throws IOException {
		try (XSSFWorkbook libro = new XSSFWorkbook(); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
			XSSFSheet hoja = libro.createSheet();
			Row encabezado = hoja.createRow(0);
			List<String> titulos = List.of("SKU", "Producto", "Ventas", "Stock");
			for (int i = 0; i < titulos.size(); i++) {
				encabezado.createCell(i).setCellValue(titulos.get(i));
			}
			contenido.accept(hoja);
			libro.write(salida);
			return salida.toByteArray();
		}
	}

	private static void agregarFila(XSSFSheet hoja, int numero, double codigo, String nombre, double ventas, double stock) {
		Row fila = hoja.createRow(numero);
		fila.createCell(0).setCellValue(codigo);
		fila.createCell(1).setCellValue(nombre);
		fila.createCell(2).setCellValue(ventas);
		fila.createCell(3).setCellValue(stock);
	}
}
