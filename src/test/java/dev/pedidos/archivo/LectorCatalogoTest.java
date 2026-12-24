package dev.pedidos.archivo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import dev.pedidos.calculo.Producto;
import dev.pedidos.inventario.ProductoCatalogo;

class LectorCatalogoTest {

	private static final String ENCABEZADO = "codigo,producto,precio,tienda,bodega\n";

	private final LectorCatalogo lector = new LectorCatalogo();

	@Test
	void leeElCatalogo() {
		assertThat(leer(ENCABEZADO + "TAZ-1,Taza,9.50,3,0\n"))
				.containsExactly(new ProductoCatalogo("TAZ-1", "Taza", new BigDecimal("9.5"), 3, 0));
	}

	@Test
	void consideraRepetidosLosCodigosQueSoloCambianEnMayusculas() {
		assertThatExceptionOfType(ArchivoInvalidoException.class)
				.isThrownBy(() -> leer(ENCABEZADO + "taz-1,Taza,9,3,0\nTAZ-1,Taza,9,3,0\n"))
				.satisfies(ex -> assertThat(ex.errores())
						.containsExactly(new ErrorArchivo(3, "El código TAZ-1 ya aparece en la fila 2.")));
	}

	@Test
	void rechazaTextosQueNoCabenEnLaBase() {
		assertThatExceptionOfType(ArchivoInvalidoException.class)
				.isThrownBy(() -> leer(ENCABEZADO + "X".repeat(41) + "," + "Y".repeat(121) + ",9,3,0\n"))
				.satisfies(ex -> assertThat(ex.errores()).hasSize(2));
	}

	@Test
	void losArchivosDeEjemploSonValidosYCoincidenEntreSi() throws IOException {
		List<ProductoCatalogo> catalogo = lector.leer("catalogo.csv", recurso("demo/catalogo-souvenirs.csv"));
		List<Producto> ejemplo = new LectorProductos().leer("ejemplo.csv", recurso("static/ejemplo.csv"));

		assertThat(catalogo).hasSize(40);
		assertThat(ejemplo).extracting(Producto::codigo)
				.containsExactlyElementsOf(catalogo.stream().map(ProductoCatalogo::codigo).toList());
		assertThat(ejemplo).extracting(producto -> producto.stock().intValueExact())
				.containsExactlyElementsOf(catalogo.stream().map(producto -> producto.tienda() + producto.bodega()).toList());
		assertThat(lector.leer("plantilla.csv", recurso("static/plantilla-catalogo.csv"))).hasSize(3);
	}

	private List<ProductoCatalogo> leer(String csv) {
		return lector.leer("catalogo.csv", csv.getBytes(StandardCharsets.UTF_8));
	}

	private static byte[] recurso(String ruta) throws IOException {
		return new ClassPathResource(ruta).getContentAsByteArray();
	}
}
