package dev.pedidos.inventario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithMockUser;

import dev.pedidos.DatosDePrueba.Escenario;
import dev.pedidos.PruebaIntegracion;
import dev.pedidos.ReglaNegocioException;
import dev.pedidos.usuarios.Rol;
import dev.pedidos.usuarios.Usuario;

@PruebaIntegracion
class InventarioServiceTest {

	private static final PageRequest PAGINA = PageRequest.of(0, 20);

	@Autowired
	private InventarioService inventario;
	@Autowired
	private Escenario escenario;
	@Autowired
	private JdbcClient jdbc;

	private Usuario admin;

	@BeforeEach
	void preparar() {
		escenario.limpiar();
		admin = escenario.usuario("admin", Rol.ADMIN);
	}

	@Test
	@WithMockUser(roles = "ADMIN")
	void unAjusteCambiaElSaldoYDejaRastro() {
		long id = escenario.producto("A", 10, 20, admin);

		inventario.ajustar(id, Ubicacion.TIENDA, 10, 7, " Tres rotos ", admin.getId());

		assertThat(escenario.saldo(id, "TIENDA")).isEqualTo(7);
		assertThat(escenario.saldo(id, "BODEGA")).isEqualTo(20);
		assertThat(inventario.movimientos(id, PAGINA)).first().satisfies(movimiento -> {
			assertThat(movimiento.getTipo()).isEqualTo(TipoMovimiento.AJUSTE);
			assertThat(movimiento.getUbicacion()).isEqualTo(Ubicacion.TIENDA);
			assertThat(movimiento.getCantidad()).isEqualTo(-3);
			assertThat(movimiento.getSaldoResultante()).isEqualTo(7);
			assertThat(movimiento.getMotivo()).isEqualTo("Tres rotos");
			assertThat(movimiento.getUsuario().getUsuario()).isEqualTo("admin");
		});
	}

	@Test
	@WithMockUser(roles = "ADMIN")
	void rechazaUnConteoHechoSobreUnSaldoViejo() {
		long id = escenario.producto("A", 10, 20, admin);

		assertThatExceptionOfType(ReglaNegocioException.class)
				.isThrownBy(() -> inventario.ajustar(id, Ubicacion.TIENDA, 12, 11, "Conteo", admin.getId()))
				.withMessageContaining("cambió de 12 a 10");

		assertThat(escenario.saldo(id, "TIENDA")).isEqualTo(10);
		assertThat(escenario.movimientos(id)).isEqualTo(2);
	}

	@Test
	@DisplayName("si varias personas ajustan a la vez sobre el mismo saldo, solo gana una")
	void losAjustesSimultaneosNoSePisan() throws Exception {
		long id = escenario.producto("A", 0, 20, admin);
		int personas = 6;
		CyclicBarrier salida = new CyclicBarrier(personas);
		List<Callable<Boolean>> ajustes = IntStream.range(0, personas)
				.<Callable<Boolean>>mapToObj(persona -> () -> {
					SecurityContextHolder.getContext().setAuthentication(
							UsernamePasswordAuthenticationToken.authenticated("bodega", null,
									AuthorityUtils.createAuthorityList("ROLE_BODEGA")));
					try {
						salida.await(10, TimeUnit.SECONDS);
						inventario.ajustar(id, Ubicacion.BODEGA, 20, persona, "Conteo", admin.getId());
						return true;
					}
					catch (ReglaNegocioException ex) {
						return false;
					}
					finally {
						SecurityContextHolder.clearContext();
					}
				}).toList();

		int guardados = 0;
		try (ExecutorService hilos = Executors.newFixedThreadPool(personas)) {
			for (Future<Boolean> resultado : hilos.invokeAll(ajustes, 30, TimeUnit.SECONDS)) {
				guardados += resultado.get() ? 1 : 0;
			}
		}

		assertThat(guardados).isEqualTo(1);
		assertThat(escenario.movimientos(id)).isEqualTo(2);
	}

	@Test
	@WithMockUser(roles = "BODEGA")
	void bodegaNoPuedeAjustarElSaldoDeTienda() {
		long id = escenario.producto("A", 10, 20, admin);

		assertThatExceptionOfType(AuthorizationDeniedException.class)
				.isThrownBy(() -> inventario.ajustar(id, Ubicacion.TIENDA, 10, 5, "Conteo", admin.getId()));

		assertThat(escenario.saldo(id, "TIENDA")).isEqualTo(10);
	}

	@Test
	void traspasarBajaBodegaYSubeTiendaPorIgual() {
		long id = escenario.producto("A", 1, 20, admin);
		long intacto = escenario.producto("B", 1, 5, admin);

		int unidades = inventario.traspasarATienda(conNulos(id, 8, intacto, null), Map.of(id, 20, intacto, 5), admin.getId());

		assertThat(unidades).isEqualTo(8);
		assertThat(escenario.saldo(id, "TIENDA")).isEqualTo(9);
		assertThat(escenario.saldo(id, "BODEGA")).isEqualTo(12);
		assertThat(inventario.movimientos(id, PAGINA).getContent().subList(0, 2))
				.allSatisfy(movimiento -> assertThat(movimiento.getTipo()).isEqualTo(TipoMovimiento.TRASPASO))
				.extracting(Movimiento::getCantidad).containsExactly(8, -8);
		assertThat(escenario.movimientos(intacto)).isEqualTo(2);
	}

	@Test
	void unTraspasoQueNoAlcanzaORepetidoNoMueveNada() {
		long id = escenario.producto("A", 1, 20, admin);
		long corto = escenario.producto("B", 1, 5, admin);

		assertThatExceptionOfType(ReglaNegocioException.class)
				.isThrownBy(() -> inventario.traspasarATienda(Map.of(id, 1, corto, 6), Map.of(id, 20, corto, 5), admin.getId()))
				.withMessage("No se pasó nada. Imán B: solo hay 5 en bodega.");
		inventario.traspasarATienda(Map.of(id, 8), Map.of(id, 20), admin.getId());
		assertThatExceptionOfType(ReglaNegocioException.class)
				.isThrownBy(() -> inventario.traspasarATienda(Map.of(id, 8), Map.of(id, 20), admin.getId()))
				.withMessageContaining("cambió y ahora es 12");
		assertThatExceptionOfType(ReglaNegocioException.class)
				.isThrownBy(() -> inventario.traspasarATienda(Map.of(id, 0), Map.of(id, 12), admin.getId()));

		assertThat(escenario.saldo(id, "TIENDA")).isEqualTo(9);
		assertThat(escenario.saldo(corto, "BODEGA")).isEqualTo(5);
	}

	private static Map<Long, Integer> conNulos(long uno, Integer cantidadUno, long dos, Integer cantidadDos) {
		Map<Long, Integer> cantidades = new HashMap<>();
		cantidades.put(uno, cantidadUno);
		cantidades.put(dos, cantidadDos);
		return cantidades;
	}

	@Test
	void importarCreaLosNuevosYNoPisaSaldosExistentes() {
		long id = escenario.producto("A", 10, 20, admin);

		ResultadoImportacion resultado = inventario.importar(List.of(
				new ProductoCatalogo("a", "Imán renombrado", new BigDecimal("4"), 999, 999),
				new ProductoCatalogo("B", "Taza", new BigDecimal("9.5"), 3, 0)), admin.getId());

		assertThat(resultado).isEqualTo(new ResultadoImportacion(1, 1));
		assertThat(inventario.obtener(id).getProducto().getNombre()).isEqualTo("Imán renombrado");
		assertThat(escenario.saldo(id, "TIENDA")).isEqualTo(10);
		assertThat(inventario.buscar("taza", false, PAGINA)).singleElement()
				.satisfies(taza -> assertThat(taza.getTotal()).isEqualTo(3));
	}

	@Test
	void unaImportacionQueFallaNoDejaNadaAMedias() {
		assertThatExceptionOfType(DataIntegrityViolationException.class).isThrownBy(() -> inventario.importar(List.of(
				new ProductoCatalogo("A", "Bueno", BigDecimal.ONE, 1, 1),
				new ProductoCatalogo("B", "Malo", new BigDecimal("-1"), 1, 1)), admin.getId()));

		assertThat(inventario.buscar("", true, PAGINA)).isEmpty();
	}

	@Test
	void buscaSinImportarAcentosNiMayusculas() {
		escenario.producto("IMA-1", 1, 1, admin);

		assertThat(inventario.buscar("IMAN", false, PAGINA)).hasSize(1);
		assertThat(inventario.buscar("ima-1", false, PAGINA)).hasSize(1);
		assertThat(inventario.buscar("taza", false, PAGINA)).isEmpty();
	}

	@Test
	void noDesactivaUnProductoConUnidades() {
		long conStock = escenario.producto("A", 0, 1, admin);
		long sinStock = escenario.producto("B", 0, 0, admin);

		assertThatExceptionOfType(ReglaNegocioException.class)
				.isThrownBy(() -> inventario.editar(conStock, "Imán", BigDecimal.ONE, false));
		inventario.editar(sinStock, "Imán", BigDecimal.ONE, false);

		assertThat(inventario.buscar("", false, PAGINA)).extracting(Existencia::getProducto)
				.extracting(Producto::getCodigo).containsExactly("A");
	}

	@Test
	void unCodigoRepetidoSeExplica() {
		escenario.producto("A", 0, 0, admin);

		assertThatExceptionOfType(ReglaNegocioException.class)
				.isThrownBy(() -> inventario.crear(" a ", "Otro", BigDecimal.ONE)).withMessage("El código «A» ya existe.");
	}

	@Test
	void laBaseDeDatosProtegeElHistorialYLosSaldos() {
		long id = escenario.producto("A", 1, 1, admin);

		assertThatExceptionOfType(DataAccessException.class)
				.isThrownBy(() -> jdbc.sql("update movimiento set cantidad = 5").update());
		assertThatExceptionOfType(DataAccessException.class)
				.isThrownBy(() -> jdbc.sql("delete from movimiento").update());
		assertThatExceptionOfType(DataIntegrityViolationException.class)
				.isThrownBy(() -> jdbc.sql("update existencia set tienda = -1 where producto_id = ?").param(id).update());
	}
}
