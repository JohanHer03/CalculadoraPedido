package dev.pedidos.calculo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CalculadoraPedidoTest {

	private static final Parametros SEMANAL = new Parametros(30, 7, 0, 3);

	private final CalculadoraPedido calculadora = new CalculadoraPedido();

	@ParameterizedTest(name = "{0}: ventas {1}, stock {2} -> pedir {3} ({4})")
	@CsvSource({
			"falta para el objetivo,          300, 40,  60,  PEDIR",
			"stock justo en el objetivo,      300, 100, 0,   SUFICIENTE",
			"falta una fracción de unidad,    300, 99.5, 1,  PEDIR",
			"stock de sobra no resta,         300, 500, 0,   SUFICIENTE",
			"agotado con ventas,              300, 0,   100, AGOTADO",
			"sin ventas,                      0,   12,  0,   SIN_VENTAS",
			"sin ventas ni stock,             0,   0,   0,   SIN_VENTAS",
			"objetivo fraccionado hacia arriba, 10, 0,  4,   AGOTADO",
			"ventas por kilo,                 45.5, 3.2, 12, PEDIR",
	})
	void calculaLaCantidadYElEstado(String caso, BigDecimal ventas, BigDecimal stock, long cantidad, Estado estado) {
		LineaPedido linea = calcular(ventas, stock, SEMANAL);

		assertThat(linea.cantidad()).isEqualTo(cantidad);
		assertThat(linea.estado()).isEqualTo(estado);
	}

	@Test
	@DisplayName("no pide de más por redondear la venta diaria antes de tiempo")
	void noAcumulaErrorDeRedondeo() {
		// 10 / 30 × 30 son exactamente 10. Con la venta diaria redondeada a 0.34 serían 11.
		LineaPedido linea = calcular(BigDecimal.TEN, BigDecimal.ZERO, new Parametros(30, 27, 0, 3));

		assertThat(linea.cantidad()).isEqualTo(10);
	}

	@Test
	void losDiasDeSeguridadAumentanElPedido() {
		BigDecimal ventas = new BigDecimal("300");
		BigDecimal stock = new BigDecimal("40");

		assertThat(calcular(ventas, stock, new Parametros(30, 7, 0, 0)).cantidad()).isEqualTo(30);
		assertThat(calcular(ventas, stock, new Parametros(30, 7, 0, 3)).cantidad()).isEqualTo(60);
	}

	@Test
	@DisplayName("pidiendo el lunes con entrega el miércoles, alcanza hasta el miércoles siguiente")
	void cubreHastaQueLlegaElSiguientePedido() {
		// 10 al día y 40 en stock: 9 días de venta son 90, así que faltan 50. Sin contar la entrega serían 30.
		LineaPedido linea = calcular(new BigDecimal("300"), new BigDecimal("40"), new Parametros(30, 7, 2, 0));

		assertThat(linea.cantidad()).isEqualTo(50);
	}

	@Test
	void informaVentaDiariaYDiasDeInventario() {
		LineaPedido linea = calcular(new BigDecimal("100"), new BigDecimal("25"), SEMANAL);

		assertThat(linea.ventaDiaria()).isEqualByComparingTo("3.33");
		assertThat(linea.diasInventario()).isEqualByComparingTo("7.5");
	}

	@Test
	void sinVentasNoHayDiasDeInventario() {
		assertThat(calcular(BigDecimal.ZERO, BigDecimal.TEN, SEMANAL).diasInventario()).isNull();
	}

	@Test
	void resumeElPedidoYConservaElOrden() {
		Pedido pedido = calculadora.calcular(List.of(
				producto("B", "300", "40"),
				producto("A", "300", "500"),
				producto("C", "30", "0")), SEMANAL);

		assertThat(pedido.resumen()).isEqualTo(new Pedido.Resumen(3, 2, 70));
		assertThat(pedido.lineas()).extracting(LineaPedido::codigo).containsExactly("B", "A", "C");
	}

	@Test
	void rechazaParametrosImposibles() {
		assertThatIllegalArgumentException().isThrownBy(() -> new Parametros(30, 7, -1, 3));
		assertThatIllegalArgumentException().isThrownBy(() -> new Parametros(0, 7, 2, 3));
		assertThatIllegalArgumentException().isThrownBy(() -> new Parametros(30, 0, 2, 3));
		assertThatIllegalArgumentException().isThrownBy(() -> new Parametros(30, 7, 2, -1));
	}

	private LineaPedido calcular(BigDecimal ventas, BigDecimal stock, Parametros parametros) {
		return calculadora.calcular(List.of(new Producto("1", "Producto", ventas, stock)), parametros)
				.lineas().getFirst();
	}

	private static Producto producto(String codigo, String ventas, String stock) {
		return new Producto(codigo, "Producto " + codigo, new BigDecimal(ventas), new BigDecimal(stock));
	}
}
