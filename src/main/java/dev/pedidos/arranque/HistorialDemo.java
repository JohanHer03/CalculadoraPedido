package dev.pedidos.arranque;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import dev.pedidos.inventario.ProductoCatalogo;

/**
 * Inventa un mes de ventas para que la demo pueda sugerir un pedido desde el primer día.
 *
 * <p>Escribe directo en la base porque son datos con fecha pasada, algo que el sistema no permite a nadie. Los saldos
 * y movimientos cuadran igual: cada producto empieza con lo que después se vende y termina con el saldo del catálogo.
 */
@Component
class HistorialDemo {

	private static final int DIAS = 30;
	private static final int VENTAS_POR_DIA = 12;

	private final JdbcTemplate jdbc;

	HistorialDemo(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	private record Articulo(long id, BigDecimal precio) {
	}

	/** Momento de una venta. Ordena las ventas para que su número siga a la fecha. */
	private record Turno(int dia, int numero) implements Comparable<Turno> {

		@Override
		public int compareTo(Turno otro) {
			return dia == otro.dia ? Integer.compare(numero, otro.numero) : Integer.compare(dia, otro.dia);
		}
	}

	/**
	 * @param catalogo productos que ya existen con saldo en cero, y el saldo con el que deben quedar
	 * @param vendidas unidades vendidas en el mes, por código
	 */
	void crear(List<ProductoCatalogo> catalogo, Map<String, Integer> vendidas, long idAdmin, long idVendedor) {
		LocalDate inicio = LocalDate.now().minusDays(DIAS);
		Map<String, Articulo> articulos = new HashMap<>();
		jdbc.query("select id, codigo, precio from producto", fila -> {
			articulos.put(fila.getString("codigo"), new Articulo(fila.getLong("id"), fila.getBigDecimal("precio")));
		});
		Map<Long, Integer> saldos = new HashMap<>();
		List<Object[]> movimientos = new ArrayList<>();
		Map<Turno, Map<Articulo, Integer>> ventas = new TreeMap<>();

		OffsetDateTime carga = fecha(inicio.minusDays(1), 9 * 60);
		for (int i = 0; i < catalogo.size(); i++) {
			ProductoCatalogo fila = catalogo.get(i);
			Articulo articulo = articulos.get(fila.codigo());
			int unidades = vendidas.getOrDefault(fila.codigo(), 0);
			int tienda = fila.tienda() + unidades;
			saldos.put(articulo.id(), tienda);
			cargaInicial(movimientos, articulo, idAdmin, "TIENDA", tienda, carga);
			cargaInicial(movimientos, articulo, idAdmin, "BODEGA", fila.bodega(), carga);
			for (int unidad = 0; unidad < unidades; unidad++) {
				Turno turno = new Turno(unidad * DIAS / unidades, (unidad * 7 + i * 5) % VENTAS_POR_DIA);
				ventas.computeIfAbsent(turno, nuevo -> new HashMap<>()).merge(articulo, 1, Integer::sum);
			}
			jdbc.update("update existencia set tienda = ?, bodega = ? where producto_id = ?",
					fila.tienda(), fila.bodega(), articulo.id());
		}

		List<Object[]> lineas = new ArrayList<>();
		ventas.forEach((turno, articulosVendidos) -> {
			OffsetDateTime momento = fecha(inicio.plusDays(turno.dia()), 10 * 60 + turno.numero() * 45);
			BigDecimal total = articulosVendidos.entrySet().stream()
					.map(venta -> venta.getKey().precio().multiply(BigDecimal.valueOf(venta.getValue())))
					.reduce(BigDecimal.ZERO, BigDecimal::add);
			long idVenta = jdbc.queryForObject(
					"insert into venta (clave, usuario_id, total, creado_en) values (?, ?, ?, ?) returning id",
					Long.class, UUID.randomUUID(), idVendedor, total, momento);
			articulosVendidos.forEach((articulo, cantidad) -> {
				lineas.add(new Object[] { idVenta, articulo.id(), cantidad, articulo.precio() });
				int saldo = saldos.merge(articulo.id(), -cantidad, Integer::sum);
				movimientos.add(new Object[] { articulo.id(), idVendedor, "TIENDA", "VENTA", -cantidad, saldo, "Venta " + idVenta, momento });
			});
		});
		jdbc.batchUpdate("insert into venta_linea (venta_id, producto_id, cantidad, precio) values (?, ?, ?, ?)", lineas);
		jdbc.batchUpdate("""
				insert into movimiento (producto_id, usuario_id, ubicacion, tipo, cantidad, saldo_resultante, motivo, creado_en)
				values (?, ?, ?, ?, ?, ?, ?, ?)
				""", movimientos);
	}

	private static void cargaInicial(List<Object[]> movimientos, Articulo articulo, long idUsuario, String ubicacion,
			int cantidad, OffsetDateTime momento) {
		if (cantidad > 0) {
			movimientos.add(new Object[] { articulo.id(), idUsuario, ubicacion, "CARGA_INICIAL", cantidad, cantidad,
					"Importación de catálogo", momento });
		}
	}

	private static OffsetDateTime fecha(LocalDate dia, int minutoDelDia) {
		Instant momento = dia.atTime(minutoDelDia / 60, minutoDelDia % 60).atZone(ZoneId.systemDefault()).toInstant();
		return momento.atOffset(ZoneOffset.UTC);
	}
}
