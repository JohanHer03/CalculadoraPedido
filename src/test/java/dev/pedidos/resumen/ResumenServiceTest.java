package dev.pedidos.resumen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import dev.pedidos.DatosDePrueba.Escenario;
import dev.pedidos.PruebaIntegracion;
import dev.pedidos.reposicion.PedidoService;
import dev.pedidos.resumen.Resumen.Accion;
import dev.pedidos.usuarios.Rol;
import dev.pedidos.usuarios.Usuario;
import dev.pedidos.ventas.VentaService;

@PruebaIntegracion
class ResumenServiceTest {

	private static final LocalDate HOY = LocalDate.now();

	@Autowired
	private ResumenService resumenes;
	@Autowired
	private PedidoService pedidos;
	@Autowired
	private VentaService ventas;
	@Autowired
	private Escenario escenario;

	private Usuario vendedor;

	@BeforeEach
	void preparar() {
		escenario.limpiar();
		vendedor = escenario.usuario("vendedor", Rol.VENDEDOR);
	}

	@Test
	void unaTiendaVaciaNoFalla() {
		Resumen resumen = resumenes.preparar(HOY);

		assertThat(resumen.dias()).hasSize(7);
		assertThat(resumen.periodo().ventas()).isZero();
		assertThat(resumen.periodo().total()).isZero();
		assertThat(resumen.porAgotarse()).isEmpty();
		assertThat(resumen.entregas()).isEmpty();
	}

	@Test
	void ordenaLoQueSeAgotaYDiceQueHacer() {
		// Venden 10 por día durante 30 días, con 3 días de reserva: el límite es 30.
		long justo = escenario.producto("JUSTO", 30, 0, vendedor);
		long bajo = escenario.producto("BAJO", 29, 5, vendedor);
		long enCamino = escenario.producto("CAMINO", 0, 0, vendedor);
		escenario.producto("QUIETO", 0, 0, vendedor);
		for (long producto : new long[] { justo, bajo, enCamino }) {
			escenario.ventaPasada(producto, 300, 30, vendedor);
		}
		pedidos.enviar(UUID.randomUUID(), 0, Map.of(enCamino, 5), vendedor.getId());

		assertThat(resumenes.preparar(HOY).porAgotarse())
				.extracting(faltante -> faltante.linea().existencia().getProducto().getCodigo(), Resumen.Faltante::accion)
				.containsExactly(tuple("CAMINO", Accion.ESPERAR), tuple("QUIETO", Accion.PEDIR), tuple("BAJO", Accion.PASAR));
	}

	@Test
	void avisaCuandoUnPedidoYaDebioLlegar() {
		long iman = escenario.producto("IMA", 10, 0, vendedor);
		pedidos.enviar(UUID.randomUUID(), 0, Map.of(iman, 5), vendedor.getId());

		assertThat(resumenes.preparar(HOY.plusDays(2)).entregas()).singleElement().satisfies(entrega -> {
			assertThat(entrega.esperada()).isEqualTo(HOY.plusDays(2));
			assertThat(entrega.atrasada()).isFalse();
		});
		assertThat(resumenes.preparar(HOY.plusDays(3)).entregas().getFirst().atrasada()).isTrue();
	}

	@Test
	void sumaLasVentasSinLasCanceladas() {
		long iman = escenario.producto("IMA", 10, 0, vendedor);
		ventas.cobrar(UUID.randomUUID(), Map.of(iman, 2), new BigDecimal("7.00"), vendedor.getId());
		long cancelada = ventas.cobrar(UUID.randomUUID(), Map.of(iman, 1), new BigDecimal("3.50"), vendedor.getId());
		ventas.cancelar(cancelada, "Error", vendedor.getId());

		Resumen resumen = resumenes.preparar(HOY);

		assertThat(resumen.dias().getFirst().cobrado().ventas()).isEqualTo(1);
		assertThat(resumen.periodo().total()).isEqualByComparingTo("7.00");
	}
}
