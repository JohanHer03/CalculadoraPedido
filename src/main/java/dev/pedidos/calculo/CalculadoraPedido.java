package dev.pedidos.calculo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import org.springframework.stereotype.Component;

/**
 * Regla de reposición:
 *
 * <pre>
 * venta diaria = ventas / días de venta
 * objetivo     = venta diaria × (días de cobertura + días de entrega + días de seguridad)
 * pedido       = objetivo − stock, hacia arriba y nunca menor que cero
 * </pre>
 */
@Component
public class CalculadoraPedido {

	public Pedido calcular(List<Producto> productos, Parametros parametros) {
		return Pedido.de(parametros, productos.stream()
				.map(producto -> calcularLinea(producto, parametros))
				.toList());
	}

	private LineaPedido calcularLinea(Producto producto, Parametros parametros) {
		long cantidad = cantidadPorPedir(producto, parametros);
		return new LineaPedido(
				producto.codigo(),
				producto.nombre(),
				producto.ventas().divide(BigDecimal.valueOf(parametros.diasVenta()), 2, RoundingMode.HALF_UP),
				producto.stock(),
				diasInventario(producto, parametros),
				cantidad,
				estado(producto, cantidad));
	}

	/**
	 * Divide una sola vez, al final. Redondear antes la venta diaria pediría unidades de más o de menos:
	 * 10 ventas en 30 días son 0.333… al día, y con 0.34 el error crece con cada día de cobertura.
	 */
	private long cantidadPorPedir(Producto producto, Parametros parametros) {
		BigDecimal diasVenta = BigDecimal.valueOf(parametros.diasVenta());
		BigDecimal objetivo = producto.ventas().multiply(BigDecimal.valueOf(parametros.diasObjetivo()));
		BigDecimal cubierto = producto.stock().multiply(diasVenta);
		return objetivo.subtract(cubierto)
				.max(BigDecimal.ZERO)
				.divide(diasVenta, 0, RoundingMode.CEILING)
				.longValueExact();
	}

	private BigDecimal diasInventario(Producto producto, Parametros parametros) {
		if (producto.ventas().signum() == 0) {
			return null;
		}
		return producto.stock()
				.multiply(BigDecimal.valueOf(parametros.diasVenta()))
				.divide(producto.ventas(), 1, RoundingMode.HALF_UP);
	}

	private Estado estado(Producto producto, long cantidad) {
		if (producto.ventas().signum() == 0) {
			return Estado.SIN_VENTAS;
		}
		if (producto.stock().signum() == 0) {
			return Estado.AGOTADO;
		}
		return cantidad > 0 ? Estado.PEDIR : Estado.SUFICIENTE;
	}
}
