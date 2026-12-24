package dev.pedidos.archivo;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import dev.pedidos.calculo.Producto;

/** Lee el reporte que usa la calculadora: codigo, producto, ventas y stock. */
@Component
public class LectorProductos {

	static final int MAXIMO_PRODUCTOS = 10_000;

	private static final Tabla.Columna VENTAS = new Tabla.Columna("ventas", Set.of("ventas", "venta", "vendidos", "unidades vendidas"));
	private static final Tabla.Columna STOCK = new Tabla.Columna("stock", Set.of("stock", "existencia", "existencias", "inventario"));

	public List<Producto> leer(String nombreArchivo, byte[] contenido) {
		Tabla tabla = Tabla.de(LectorHoja.leer(nombreArchivo, contenido),
				List.of(ColumnasProducto.CODIGO, ColumnasProducto.PRODUCTO, VENTAS, STOCK), MAXIMO_PRODUCTOS);
		ColumnasProducto columnas = new ColumnasProducto();
		List<Producto> productos = new ArrayList<>();
		for (Tabla.Registro registro : tabla.registros()) {
			String codigo = registro.texto(ColumnasProducto.CODIGO);
			String nombre = registro.texto(ColumnasProducto.PRODUCTO);
			BigDecimal ventas = registro.cantidad(VENTAS);
			BigDecimal stock = registro.cantidad(STOCK);
			columnas.comprobarUnico(registro, codigo);
			if (registro.valido()) {
				productos.add(new Producto(codigo, nombre, ventas, stock));
			}
		}
		tabla.comprobarErrores();
		return productos;
	}
}
