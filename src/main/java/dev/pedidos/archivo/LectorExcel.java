package dev.pedidos.archivo;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/** Lee la primera hoja de un .xlsx. De las fórmulas usa el último valor que guardó Excel. */
final class LectorExcel {

	private LectorExcel() {
	}

	static List<Fila> leer(byte[] contenido) {
		try (XSSFWorkbook libro = new XSSFWorkbook(new ByteArrayInputStream(contenido))) {
			DataFormatter formateador = new DataFormatter(Locale.ROOT);
			formateador.setUseCachedValuesForFormulaCells(true);
			List<Fila> filas = new ArrayList<>();
			for (Row row : libro.getSheetAt(0)) {
				List<Fila.Celda> celdas = new ArrayList<>();
				for (int columna = 0; columna < row.getLastCellNum(); columna++) {
					celdas.add(celda(row.getCell(columna), formateador));
				}
				filas.add(new Fila(row.getRowNum() + 1, celdas));
			}
			return filas;
		}
		catch (IOException | RuntimeException ex) {
			// POI lanza distintas excepciones sin tipo común cuando el archivo está dañado o no es un .xlsx.
			throw new ArchivoInvalidoException("No se pudo abrir el Excel. Guárdalo de nuevo como .xlsx e inténtalo otra vez.");
		}
	}

	private static Fila.Celda celda(Cell cell, DataFormatter formateador) {
		if (cell == null) {
			return Fila.Celda.VACIA;
		}
		CellType tipo = cell.getCellType() == CellType.FORMULA ? cell.getCachedFormulaResultType() : cell.getCellType();
		if (tipo != CellType.NUMERIC) {
			return Fila.Celda.deTexto(formateador.formatCellValue(cell));
		}
		BigDecimal numero = BigDecimal.valueOf(cell.getNumericCellValue());
		// Con formato General, un código de barras de 13 dígitos se mostraría como 7.501E+12.
		String texto = "General".equals(cell.getCellStyle().getDataFormatString())
				? numero.stripTrailingZeros().toPlainString()
				: formateador.formatCellValue(cell);
		return new Fila.Celda(texto.strip(), numero);
	}
}
