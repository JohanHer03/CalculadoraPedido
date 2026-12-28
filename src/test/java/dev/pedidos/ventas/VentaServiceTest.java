package dev.pedidos.ventas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.simple.JdbcClient;

import dev.pedidos.DatosDePrueba.Escenario;
import dev.pedidos.PruebaIntegracion;
import dev.pedidos.ReglaNegocioException;
import dev.pedidos.inventario.InventarioService;
import dev.pedidos.inventario.Movimiento;
import dev.pedidos.inventario.TipoMovimiento;
import dev.pedidos.usuarios.Rol;
import dev.pedidos.usuarios.Usuario;

/** Cada producto del escenario cuesta 3.50. */
@PruebaIntegracion
class VentaServiceTest {

	private static final PageRequest PAGINA = PageRequest.of(0, 20);

	@Autowired
	private VentaService ventas;
	@Autowired
	private InventarioService inventario;
	@Autowired
	private Escenario escenario;
	@Autowired
	private JdbcClient jdbc;

	private Usuario vendedor;
	private long iman;
	private long taza;

	@BeforeEach
	void preparar() {
		escenario.limpiar();
		vendedor = escenario.usuario("vendedor", Rol.VENDEDOR);
		iman = escenario.producto("IMA", 5, 20, vendedor);
		taza = escenario.producto("TAZ", 3, 20, vendedor);
	}

	@Test
	void cobrarDescuentaDeTiendaYDejaRastro() {
		long id = cobrar(Map.of(iman, 2, taza, 1), "10.50");

		assertThat(escenario.saldo(iman, "TIENDA")).isEqualTo(3);
		assertThat(escenario.saldo(taza, "TIENDA")).isEqualTo(2);
		assertThat(escenario.saldo(iman, "BODEGA")).isEqualTo(20);
		assertThat(ventas.obtener(id, false, vendedor.getId())).satisfies(venta -> {
			assertThat(venta.getTotal()).isEqualByComparingTo("10.50");
			assertThat(venta.getLineas()).extracting(VentaLinea::getCantidad).containsExactlyInAnyOrder(2, 1);
		});
		Movimiento ultimo = inventario.movimientos(iman, PAGINA).getContent().getFirst();
		assertThat(ultimo.getTipo()).isEqualTo(TipoMovimiento.VENTA);
		assertThat(ultimo.getCantidad()).isEqualTo(-2);
		assertThat(ultimo.getSaldoResultante()).isEqualTo(3);
		assertThat(ultimo.getMotivo()).isEqualTo("Venta " + id);
	}

	@Test
	void sePuedeVenderHastaLaUltimaUnidad() {
		cobrar(Map.of(iman, 5), "17.50");

		assertThat(escenario.saldo(iman, "TIENDA")).isZero();
	}

	@Test
	void siUnProductoNoAlcanzaNoSeVendeNinguno() {
		Map<Long, Integer> cantidades = new LinkedHashMap<>();
		cantidades.put(iman, 2);
		cantidades.put(taza, 4);

		assertThatExceptionOfType(ReglaNegocioException.class).isThrownBy(() -> cobrar(cantidades, "21"))
				.withMessage("No se cobró. Imán TAZ: Solo hay 3 en tienda.");

		sinVentas();
	}

	@Test
	void siCambioUnPrecioSePideConfirmarElTotalNuevo() {
		inventario.editar(iman, "Imán", new BigDecimal("4.00"), true);

		assertThatExceptionOfType(ReglaNegocioException.class).isThrownBy(() -> cobrar(Map.of(iman, 2), "7.00"))
				.withMessageContaining("cambió de $7.00 a $8.00");

		sinVentas();
	}

	@Test
	void cambiarElPrecioNoAlteraLasVentasAnteriores() {
		long id = cobrar(Map.of(iman, 2), "7.00");

		inventario.editar(iman, "Imán", new BigDecimal("99"), true);

		assertThat(ventas.obtener(id, false, vendedor.getId()).getLineas()).singleElement()
				.satisfies(linea -> assertThat(linea.getPrecio()).isEqualByComparingTo("3.50"));
	}

	@Test
	void noSeVendeUnProductoInactivoNiUnaVentaVacia() {
		long agotado = escenario.producto("LLA", 0, 0, vendedor);
		inventario.editar(agotado, "Llavero", BigDecimal.ONE, false);

		assertThatExceptionOfType(ReglaNegocioException.class).isThrownBy(() -> cobrar(Map.of(agotado, 1), "1"))
				.withMessageContaining("Ya no está a la venta");
		assertThatExceptionOfType(ReglaNegocioException.class).isThrownBy(() -> cobrar(Map.of(), "0"));

		sinVentas();
	}

	@Test
	void variosVendedoresNoVendenMasDeLoQueHay() throws Exception {
		List<Boolean> cobradas = aLaVez(8, vez -> () -> {
			try {
				cobrar(Map.of(iman, 1), "3.50");
				return true;
			}
			catch (ReglaNegocioException ex) {
				return false;
			}
		});

		assertThat(cobradas).filteredOn(cobrada -> cobrada).hasSize(5);
		assertThat(escenario.saldo(iman, "TIENDA")).isZero();
		assertThat(contar("venta")).isEqualTo(5);
	}

	@Test
	void repetirElMismoCobroALaVezCreaUnaSolaVenta() throws Exception {
		UUID clave = UUID.randomUUID();

		List<Long> numeros = aLaVez(6, vez -> () -> ventas.cobrar(clave, Map.of(iman, 1), new BigDecimal("3.50"), vendedor.getId()));

		assertThat(numeros).containsOnly(numeros.getFirst());
		assertThat(contar("venta")).isEqualTo(1);
		assertThat(escenario.saldo(iman, "TIENDA")).isEqualTo(4);
	}

	@Test
	void ventasConLosMismosProductosEnOtroOrdenNoSeTraban() throws Exception {
		long postal = escenario.producto("POS", 100, 0, vendedor);
		long gorra = escenario.producto("GOR", 100, 0, vendedor);

		aLaVez(20, vez -> () -> {
			Map<Long, Integer> cantidades = new LinkedHashMap<>();
			cantidades.put(vez % 2 == 0 ? postal : gorra, 1);
			cantidades.put(vez % 2 == 0 ? gorra : postal, 1);
			return cobrar(cantidades, "7.00");
		});

		assertThat(escenario.saldo(postal, "TIENDA")).isEqualTo(80);
		assertThat(escenario.saldo(gorra, "TIENDA")).isEqualTo(80);
	}

	@Test
	void elDiaSumaSusVentasYCadaVendedorVeLasSuyas() {
		Usuario otro = escenario.usuario("otro", Rol.VENDEDOR);
		long mia = cobrar(Map.of(iman, 2, taza, 1), "10.50");
		long ajena = ventas.cobrar(UUID.randomUUID(), Map.of(iman, 1), new BigDecimal("3.50"), otro.getId());
		LocalDate hoy = LocalDate.now();

		VentasDelDia mias = ventas.delDia(hoy, false, vendedor.getId(), PAGINA);
		VentasDelDia todas = ventas.delDia(hoy, true, vendedor.getId(), PAGINA);

		assertThat(mias.ventas()).singleElement().satisfies(venta -> {
			assertThat(venta.id()).isEqualTo(mia);
			assertThat(venta.unidades()).isEqualTo(3);
		});
		assertThat(mias.cobrado().total()).isEqualByComparingTo("10.50");
		assertThat(todas.ventas()).extracting(ResumenVenta::id).containsExactly(ajena, mia);
		assertThat(todas.cobrado().total()).isEqualByComparingTo("14.00");
		assertThat(ventas.delDia(hoy.minusDays(1), true, vendedor.getId(), PAGINA).cobrado().total()).isZero();
		assertThatExceptionOfType(ReglaNegocioException.class)
				.isThrownBy(() -> ventas.obtener(ajena, false, vendedor.getId()));
	}

	@Test
	void cancelarDevuelveLasUnidadesYDejaDeSumar() {
		long cancelada = cobrar(Map.of(iman, 2, taza, 1), "10.50");
		long enPie = cobrar(Map.of(iman, 1), "3.50");

		ventas.cancelar(cancelada, "  Se cobró otro producto ", vendedor.getId());

		assertThat(escenario.saldo(iman, "TIENDA")).isEqualTo(4);
		assertThat(escenario.saldo(taza, "TIENDA")).isEqualTo(3);
		assertThat(ventas.obtener(cancelada, true, 0).getCancelacion()).satisfies(cancelacion -> {
			assertThat(cancelacion.getMotivo()).isEqualTo("Se cobró otro producto");
			assertThat(cancelacion.getUsuario().getUsuario()).isEqualTo("vendedor");
		});
		assertThat(ventas.obtener(enPie, true, 0).getCancelacion()).isNull();
		Movimiento ultimo = inventario.movimientos(iman, PAGINA).getContent().getFirst();
		assertThat(ultimo.getTipo()).isEqualTo(TipoMovimiento.CANCELACION);
		assertThat(ultimo.getCantidad()).isEqualTo(2);
		assertThat(ultimo.getSaldoResultante()).isEqualTo(4);

		VentasDelDia dia = ventas.delDia(LocalDate.now(), true, 0, PAGINA);
		assertThat(dia.ventas()).extracting(ResumenVenta::cancelada).containsExactly(false, true);
		assertThat(dia.cobrado().ventas()).isEqualTo(1);
		assertThat(dia.cobrado().total()).isEqualByComparingTo("3.50");
	}

	@Test
	void unaVentaCanceladaNoCuentaParaElPromedio() {
		escenario.ventaPasada(iman, 90, 20, vendedor);
		escenario.ventaPasada(iman, 10, 5, vendedor);

		ventas.cancelar(1, "Era una prueba", vendedor.getId());

		HistorialVentas historial = ventas.historial(LocalDate.now(), 30);
		assertThat(historial.dias()).isEqualTo(5);
		assertThat(historial.unidades(iman)).isEqualTo(10);
	}

	@Test
	void cancelarALaVezDevuelveUnaSolaVez() throws Exception {
		long id = cobrar(Map.of(iman, 2), "7.00");

		List<Boolean> canceladas = aLaVez(6, vez -> () -> {
			try {
				ventas.cancelar(id, "Error", vendedor.getId());
				return true;
			}
			catch (ReglaNegocioException ex) {
				return false;
			}
		});

		assertThat(canceladas).filteredOn(cancelada -> cancelada).hasSize(1);
		assertThat(escenario.saldo(iman, "TIENDA")).isEqualTo(5);
	}

	@Test
	void unaCancelacionSinMotivoODeUnProductoInactivoNoCambiaNada() {
		long gorra = escenario.producto("GOR", 2, 0, vendedor);
		long id = cobrar(Map.of(gorra, 2), "7.00");
		for (String motivo : List.of("  ", "x".repeat(201))) {
			assertThatExceptionOfType(ReglaNegocioException.class)
					.isThrownBy(() -> ventas.cancelar(id, motivo, vendedor.getId())).withMessageContaining("motivo");
		}
		inventario.editar(gorra, "Gorra", BigDecimal.ONE, false);

		assertThatExceptionOfType(ReglaNegocioException.class)
				.isThrownBy(() -> ventas.cancelar(id, "Error", vendedor.getId())).withMessageContaining("desactivado");

		assertThat(contar("cancelacion_venta")).isZero();
		assertThat(escenario.saldo(gorra, "TIENDA")).isZero();
	}

	@Test
	void laBaseDeDatosProtegeLasVentas() {
		ventas.cancelar(cobrar(Map.of(iman, 1), "3.50"), "Error", vendedor.getId());

		for (String cambio : List.of("update venta set total = 0", "delete from venta_linea", "update venta_linea set precio = 0",
				"delete from cancelacion_venta")) {
			assertThatExceptionOfType(DataAccessException.class).isThrownBy(() -> jdbc.sql(cambio).update());
		}
	}

	private long cobrar(Map<Long, Integer> cantidades, String total) {
		return ventas.cobrar(UUID.randomUUID(), cantidades, new BigDecimal(total), vendedor.getId());
	}

	private void sinVentas() {
		assertThat(contar("venta")).isZero();
		assertThat(escenario.saldo(iman, "TIENDA")).isEqualTo(5);
		assertThat(escenario.saldo(taza, "TIENDA")).isEqualTo(3);
	}

	private int contar(String tabla) {
		return jdbc.sql("select count(*) from " + tabla).query(Integer.class).single();
	}

	/** Suelta todas las tareas en el mismo instante y propaga cualquier error inesperado. */
	private static <T> List<T> aLaVez(int cuantas, IntFunction<Callable<T>> tarea) throws Exception {
		CyclicBarrier salida = new CyclicBarrier(cuantas);
		List<Callable<T>> tareas = IntStream.range(0, cuantas).<Callable<T>>mapToObj(vez -> () -> {
			salida.await(10, TimeUnit.SECONDS);
			return tarea.apply(vez).call();
		}).toList();
		List<T> resultados = new ArrayList<>();
		try (ExecutorService hilos = Executors.newFixedThreadPool(cuantas)) {
			for (Future<T> futuro : hilos.invokeAll(tareas, 30, TimeUnit.SECONDS)) {
				resultados.add(futuro.get());
			}
		}
		return resultados;
	}
}
