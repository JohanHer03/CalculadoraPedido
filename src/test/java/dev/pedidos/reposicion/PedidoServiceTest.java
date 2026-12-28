package dev.pedidos.reposicion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;

import dev.pedidos.DatosDePrueba.Escenario;
import dev.pedidos.PruebaIntegracion;
import dev.pedidos.ReglaNegocioException;
import dev.pedidos.inventario.InventarioService;
import dev.pedidos.inventario.TipoMovimiento;
import dev.pedidos.usuarios.Rol;
import dev.pedidos.usuarios.Usuario;

@PruebaIntegracion
class PedidoServiceTest {

	@Autowired
	private PedidoService pedidos;
	@Autowired
	private CicloService ciclos;
	@Autowired
	private InventarioService inventario;
	@Autowired
	private Escenario escenario;

	private Usuario vendedor;
	private Usuario bodega;
	private long iman;
	private long taza;

	@BeforeEach
	void preparar() {
		escenario.limpiar();
		vendedor = escenario.usuario("vendedor", Rol.VENDEDOR);
		bodega = escenario.usuario("bodega", Rol.BODEGA);
		iman = escenario.producto("IMA", 10, 30, vendedor);
		taza = escenario.producto("TAZ", 100, 100, vendedor);
	}

	/** El ejemplo del README: 300 vendidas en 30 días y quedan 40. */
	@Test
	void sugiereConLasVentasYLosDosSaldos() {
		escenario.ventaPasada(iman, 200, 30, vendedor);
		escenario.ventaPasada(iman, 100, 1, vendedor);

		Sugerencia sugerencia = pedidos.sugerir();

		assertThat(sugerencia.parametros().diasVenta()).isEqualTo(30);
		assertThat(sugerencia.porPedir()).singleElement().satisfies(linea -> {
			assertThat(linea.existencia().getProducto().getCodigo()).isEqualTo("IMA");
			assertThat(linea.ventaDiaria()).isEqualByComparingTo("10");
			assertThat(linea.cantidad()).isEqualTo(80);
		});
	}

	@Test
	void noCuentaLasVentasDeHoyNiLasDeHaceMasDeTreintaDias() {
		escenario.ventaPasada(iman, 5_000, 31, vendedor);
		escenario.ventaPasada(iman, 300, 15, vendedor);
		escenario.ventaPasada(iman, 5_000, 0, vendedor);

		assertThat(cantidadSugerida(iman)).isEqualTo(80);
	}

	@Test
	void unaTiendaNuevaPromediaSoloLosDiasQueLleva() {
		escenario.ventaPasada(iman, 20, 2, vendedor);

		assertThat(pedidos.sugerir().parametros().diasVenta()).isEqualTo(2);
		assertThat(cantidadSugerida(iman)).isEqualTo(80);
	}

	@Test
	void sinUnDiaCompletoDeVentasNoSugiere() {
		escenario.ventaPasada(iman, 500, 0, vendedor);

		assertThat(pedidos.sugerir().hayHistorial()).isFalse();
		assertThat(pedidos.sugerir().porPedir()).isEmpty();
	}

	@Test
	void loQueVieneEnCaminoNoSePideDosVecesYLoQueFaltoVuelveASugerirse() {
		escenario.ventaPasada(iman, 300, 30, vendedor);
		long pedido = enviar(0, Map.of(iman, 80));
		assertThat(cantidadSugerida(iman)).isZero();

		pedidos.recibir(pedido, Map.of(iman, 50), bodega.getId());

		assertThat(cantidadSugerida(iman)).isEqualTo(30);
	}

	@Test
	void recibirSumaABodegaLoQueLlegoAunqueNoCoincida() {
		long id = enviar(0, Map.of(iman, 5, taza, 8));

		pedidos.recibir(id, Map.of(iman, 7, taza, 0), bodega.getId());

		assertThat(escenario.saldo(iman, "BODEGA")).isEqualTo(37);
		assertThat(escenario.saldo(iman, "TIENDA")).isEqualTo(10);
		assertThat(escenario.saldo(taza, "BODEGA")).isEqualTo(100);
		assertThat(pedidos.obtener(id)).satisfies(pedido -> {
			assertThat(pedido.isEnCamino()).isFalse();
			assertThat(pedido.getReceptor().getUsuario()).isEqualTo("bodega");
			assertThat(pedido.getLineas()).extracting(PedidoLinea::getRecibida).containsExactlyInAnyOrder(7, 0);
		});
		assertThat(inventario.movimientos(iman, PageRequest.of(0, 1))).singleElement().satisfies(movimiento -> {
			assertThat(movimiento.getTipo()).isEqualTo(TipoMovimiento.RECEPCION);
			assertThat(movimiento.getMotivo()).isEqualTo("Pedido " + id);
		});
	}

	@Test
	void unaRecepcionIncompletaNoCambiaNada() {
		long id = enviar(0, Map.of(iman, 5, taza, 8));

		for (Map<Long, Integer> recibidas : List.of(Map.of(iman, 5), Map.of(iman, 5, taza, 8, 999L, 1))) {
			assertThatExceptionOfType(ReglaNegocioException.class)
					.isThrownBy(() -> pedidos.recibir(id, recibidas, bodega.getId()));
		}

		assertThat(pedidos.obtener(id).isEnCamino()).isTrue();
		assertThat(escenario.saldo(iman, "BODEGA")).isEqualTo(30);
	}

	@Test
	void recibirALaVezSumaUnaSolaVez() throws Exception {
		long id = enviar(0, Map.of(iman, 5));

		List<Boolean> recibidos = aLaVez(6, () -> aceptado(() -> pedidos.recibir(id, Map.of(iman, 5), bodega.getId())));

		assertThat(recibidos).filteredOn(recibido -> recibido).hasSize(1);
		assertThat(escenario.saldo(iman, "BODEGA")).isEqualTo(35);
	}

	@Test
	void siDosPersonasPidenALaVezSoloEntraUnPedido() throws Exception {
		List<Boolean> enviados = aLaVez(6, () -> aceptado(() -> enviar(0, Map.of(iman, 5))));

		assertThat(enviados).filteredOn(enviado -> enviado).hasSize(1);
		assertThat(pedidos.listar(PageRequest.of(0, 10))).singleElement()
				.satisfies(pedido -> assertThat(pedido.unidades()).isEqualTo(5));
	}

	@Test
	void repetirElMismoEnvioDevuelveElMismoPedido() throws Exception {
		UUID clave = UUID.randomUUID();

		List<Long> numeros = aLaVez(6, () -> pedidos.enviar(clave, 0, Map.of(iman, 5), vendedor.getId()));

		assertThat(numeros).containsOnly(numeros.getFirst());
		assertThat(pedidos.listar(PageRequest.of(0, 10))).hasSize(1);
	}

	@Test
	void rechazaUnPedidoVacioOConProductosInactivos() {
		long inactivo = escenario.producto("VIE", 0, 0, vendedor);
		inventario.editar(inactivo, "Viejo", BigDecimal.ONE, false);

		assertThatExceptionOfType(ReglaNegocioException.class).isThrownBy(() -> enviar(0, Map.of(iman, 0)));
		assertThatExceptionOfType(ReglaNegocioException.class).isThrownBy(() -> enviar(0, Map.of(inactivo, 3)));

		assertThat(pedidos.listar(PageRequest.of(0, 10))).isEmpty();
	}

	@Test
	void cambiarElCicloCambiaLaSugerencia() {
		escenario.ventaPasada(iman, 300, 30, vendedor);

		ciclos.cambiar(14, 3, 0, vendedor.getId());

		// 10 por día × 17 días, menos los 40 que hay.
		assertThat(cantidadSugerida(iman)).isEqualTo(130);
		assertThat(ciclos.vigente().getUsuario().getUsuario()).isEqualTo("vendedor");
	}

	@Test
	void unPedidoCanceladoDejaDeEstarEnCaminoYNoSePuedeRecibir() {
		escenario.ventaPasada(iman, 300, 30, vendedor);
		long id = enviar(0, Map.of(iman, 80));

		pedidos.cancelar(id, "El proveedor no tiene", false, vendedor.getId());

		assertThat(cantidadSugerida(iman)).isEqualTo(80);
		assertThat(pedidos.enCamino()).isEmpty();
		assertThat(pedidos.obtener(id)).satisfies(pedido -> {
			assertThat(pedido.isEnCamino()).isFalse();
			assertThat(pedido.getCancelador().getUsuario()).isEqualTo("vendedor");
			assertThat(pedido.getMotivoCancelacion()).isEqualTo("El proveedor no tiene");
		});
		assertThatExceptionOfType(ReglaNegocioException.class)
				.isThrownBy(() -> pedidos.recibir(id, Map.of(iman, 80), bodega.getId())).withMessageContaining("cancelado");
		assertThat(escenario.saldo(iman, "BODEGA")).isEqualTo(30);
	}

	@Test
	void soloCancelaQuienLoEnvioOUnAdministradorYNuncaDespuesDeRecibir() {
		Usuario otro = escenario.usuario("otro", Rol.VENDEDOR);
		long primero = enviar(0, Map.of(iman, 5));
		assertThatExceptionOfType(ReglaNegocioException.class)
				.isThrownBy(() -> pedidos.cancelar(primero, "Error", false, otro.getId()));
		assertThat(pedidos.obtener(primero).isEnCamino()).isTrue();
		pedidos.cancelar(primero, "Error", true, otro.getId());

		long segundo = enviar(primero, Map.of(iman, 5));
		pedidos.recibir(segundo, Map.of(iman, 5), bodega.getId());
		assertThatExceptionOfType(ReglaNegocioException.class)
				.isThrownBy(() -> pedidos.cancelar(segundo, "Error", true, vendedor.getId())).withMessageContaining("recibido");
		assertThat(pedidos.obtener(segundo).isCancelado()).isFalse();
	}

	@Test
	void siSeRecibeYSeCancelaALaVezSoloPasaUnaCosa() throws Exception {
		long id = enviar(0, Map.of(iman, 5));
		AtomicInteger turno = new AtomicInteger();

		List<Boolean> hechas = aLaVez(6, () -> turno.getAndIncrement() % 2 == 0
				? aceptado(() -> pedidos.recibir(id, Map.of(iman, 5), bodega.getId()))
				: aceptado(() -> pedidos.cancelar(id, "Error", true, vendedor.getId())));

		assertThat(hechas).filteredOn(hecha -> hecha).hasSize(1);
		assertThat(escenario.saldo(iman, "BODEGA")).isEqualTo(pedidos.obtener(id).isCancelado() ? 30 : 35);
	}

	private long enviar(long ultimoVisto, Map<Long, Integer> cantidades) {
		return pedidos.enviar(UUID.randomUUID(), ultimoVisto, cantidades, vendedor.getId());
	}

	private long cantidadSugerida(long idProducto) {
		return pedidos.sugerir().lineas().stream()
				.filter(linea -> linea.existencia().getProducto().getId() == idProducto)
				.findFirst().orElseThrow().cantidad();
	}

	private static boolean aceptado(Runnable accion) {
		try {
			accion.run();
			return true;
		}
		catch (ReglaNegocioException ex) {
			return false;
		}
	}

	private static <T> List<T> aLaVez(int cuantas, Callable<T> tarea) throws Exception {
		CyclicBarrier salida = new CyclicBarrier(cuantas);
		List<Callable<T>> tareas = Stream.<Callable<T>>generate(() -> () -> {
			salida.await(10, TimeUnit.SECONDS);
			return tarea.call();
		}).limit(cuantas).toList();
		List<T> resultados = new ArrayList<>();
		try (ExecutorService hilos = Executors.newFixedThreadPool(cuantas)) {
			for (Future<T> futuro : hilos.invokeAll(tareas, 30, TimeUnit.SECONDS)) {
				resultados.add(futuro.get());
			}
		}
		return resultados;
	}
}
