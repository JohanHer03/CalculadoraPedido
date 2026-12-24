package dev.pedidos.archivo;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import dev.pedidos.inventario.ProductoCatalogo;

/** Lee el catálogo del sistema: codigo, producto, precio, tienda y bodega. */
@Component
public class LectorCatalogo {

	static final int MAXIMO_PRODUCTOS = 2_000;
	private static final int CODIGO_MAXIMO = 40;

	private static final Tabla.Columna PRECIO = new Tabla.Columna("precio", Set.of("precio", "precio de venta"));
	private static final Tabla.Columna TIENDA = new Tabla.Columna("tienda", Set.of("tienda", "saldo tienda", "stock tienda"));
	private static final Tabla.Columna BODEGA = new Tabla.Columna("bodega", Set.of("bodega", "saldo bodega", "stock bodega"));

	public List<ProductoCatalogo> leer(String nombreArchivo, byte[] contenido) {
		Tabla tabla = Tabla.de(LectorHoja.leer(nombreArchivo, contenido),
				List.of(ColumnasProducto.CODIGO, ColumnasProducto.PRODUCTO, PRECIO, TIENDA, BODEGA), MAXIMO_PRODUCTOS);
		ColumnasProducto columnas = new ColumnasProducto();
		List<ProductoCatalogo> productos = new ArrayList<>();
		for (Tabla.Registro registro : tabla.registros()) {
			String codigo = registro.texto(ColumnasProducto.CODIGO);
			if (codigo.length() > CODIGO_MAXIMO) {
				registro.error("«codigo» tiene más de %d caracteres.".formatted(CODIGO_MAXIMO));
			}
			String nombre = registro.texto(ColumnasProducto.PRODUCTO);
			BigDecimal precio = registro.cantidad(PRECIO);
			if (precio != null && precio.scale() > 2) {
				registro.error("«precio» lleva hasta 2 decimales.");
			}
			int tienda = registro.unidades(TIENDA);
			int bodega = registro.unidades(BODEGA);
			columnas.comprobarUnico(registro, codigo);
			if (registro.valido()) {
				productos.add(new ProductoCatalogo(codigo, nombre, precio, tienda, bodega));
			}
		}
		tabla.comprobarErrores();
		return productos;
	}
}
