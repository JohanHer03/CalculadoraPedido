package dev.pedidos.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import dev.pedidos.DatosDePrueba.Escenario;
import dev.pedidos.PruebaIntegracion;
import dev.pedidos.reposicion.PedidoService;
import dev.pedidos.seguridad.UsuarioAutenticado;
import dev.pedidos.usuarios.Rol;
import dev.pedidos.usuarios.Usuario;
import dev.pedidos.ventas.VentaService;

/** Días del ciclo, cancelaciones y resumen. */
@PruebaIntegracion
class AdministracionWebTest {

	private static final String BOTON_CANCELAR_PEDIDO = "Cancelar este pedido";
	private static final String BOTON_CANCELAR_VENTA = "Cancelar esta venta";

	@Autowired
	private MockMvc mvc;
	@Autowired
	private Escenario escenario;
	@Autowired
	private PedidoService pedidos;
	@Autowired
	private VentaService ventas;

	private Usuario admin;
	private Usuario bodega;
	private Usuario vendedor;
	private Usuario otro;
	private long iman;

	@BeforeEach
	void preparar() {
		escenario.limpiar();
		admin = escenario.usuario("admin", Rol.ADMIN);
		bodega = escenario.usuario("bodega", Rol.BODEGA);
		vendedor = escenario.usuario("vendedor", Rol.VENDEDOR);
		otro = escenario.usuario("otro", Rol.VENDEDOR);
		iman = escenario.producto("IMA-1", 10, 30, admin);
	}

	@Test
	void cambiarLosDiasSeVeEnElPedidoYEnElResumen() throws Exception {
		escenario.ventaPasada(iman, 300, 30, vendedor);
		mvc.perform(como(admin, get("/ciclo"))).andExpect(content().string(not(containsString("Último cambio"))));

		mvc.perform(ciclo("14", "2", "4")).andExpect(redirectedUrl("/ciclo"));

		mvc.perform(como(admin, get("/ciclo"))).andExpect(content().string(containsString("por Nombre de admin")));
		mvc.perform(como(vendedor, get("/pedidos/nuevo"))).andExpect(content().string(allOf(
				containsString("Cubre 20 días: 14 hasta"), containsString("value=\"160\""), not(containsString("Cambiar los días")))));
		mvc.perform(como(admin, get("/resumen"))).andExpect(content().string(allOf(
				containsString("14 días entre pedidos"), containsString("160 unidades"), containsString("Pasar a tienda Imán IMA-1"))));
	}

	@ParameterizedTest
	@CsvSource({ "0,2,3", "61,2,3", "7,-1,3", "7,2,61", "7,2.5,3", "7,2,", "abc,2,3" })
	void losDiasInvalidosNoSeGuardan(String cobertura, String entrega, String seguridad) throws Exception {
		mvc.perform(ciclo(cobertura, entrega, seguridad == null ? "" : seguridad)).andExpect(status().isOk())
				.andExpect(content().string(containsString("Escribe un número entero")));

		mvc.perform(como(admin, get("/ciclo"))).andExpect(content().string(not(containsString("Último cambio"))));
	}

	@Test
	void elVendedorCancelaSuPedidoPeroNoElDeOtro() throws Exception {
		pedidos.enviar(UUID.randomUUID(), 0, Map.of(iman, 5), vendedor.getId());
		mvc.perform(como(otro, get("/pedidos/1"))).andExpect(content().string(not(containsString(BOTON_CANCELAR_PEDIDO))));
		mvc.perform(como(bodega, get("/pedidos/1"))).andExpect(content().string(not(containsString(BOTON_CANCELAR_PEDIDO))));
		mvc.perform(cancelar(otro, "/pedidos/1")).andExpect(flash().attribute("error", containsString("quien lo envió")));
		mvc.perform(cancelar(bodega, "/pedidos/1")).andExpect(status().isForbidden());
		mvc.perform(como(vendedor, get("/pedidos/1"))).andExpect(content().string(containsString(BOTON_CANCELAR_PEDIDO)));

		mvc.perform(cancelar(vendedor, "/pedidos/1")).andExpect(redirectedUrl("/pedidos/1"));

		mvc.perform(como(vendedor, get("/pedidos/1"))).andExpect(status().isOk()).andExpect(content().string(allOf(
				containsString("Cancelado el"), containsString("Motivo: &lt;b&gt;error&lt;/b&gt;"), not(containsString(BOTON_CANCELAR_PEDIDO)))));
		mvc.perform(como(bodega, get("/pedidos"))).andExpect(content().string(allOf(
				containsString("Cancelado el"), not(containsString("Recibir el pedido")))));
		mvc.perform(como(bodega, post("/pedidos/1/recepcion")).with(csrf()).param("recibidas[" + iman + "]", "5"))
				.andExpect(redirectedUrl("/pedidos/1")).andExpect(flash().attribute("error", containsString("cancelado")));
		assertThat(escenario.saldo(iman, "BODEGA")).isEqualTo(30);
	}

	@Test
	void soloElAdministradorCancelaVentas() throws Exception {
		ventas.cobrar(UUID.randomUUID(), Map.of(iman, 4), new BigDecimal("14.00"), vendedor.getId());
		mvc.perform(como(vendedor, get("/ventas/1"))).andExpect(content().string(not(containsString(BOTON_CANCELAR_VENTA))));
		mvc.perform(cancelar(vendedor, "/ventas/1")).andExpect(status().isForbidden());
		mvc.perform(como(admin, post("/ventas/1/cancelar")).param("motivo", "x")).andExpect(status().isForbidden());
		assertThat(escenario.saldo(iman, "TIENDA")).isEqualTo(6);

		mvc.perform(cancelar(admin, "/ventas/1")).andExpect(redirectedUrl("/ventas/1"));
		mvc.perform(cancelar(admin, "/ventas/1")).andExpect(flash().attribute("error", containsString("ya estaba cancelada")));

		assertThat(escenario.saldo(iman, "TIENDA")).isEqualTo(10);
		mvc.perform(como(vendedor, get("/ventas/1"))).andExpect(content().string(allOf(
				containsString("Cancelada"), containsString("por Nombre de admin"))));
		mvc.perform(como(admin, get("/ventas"))).andExpect(content().string(allOf(
				containsString("Cancelada"), containsString("0 ventas"), containsString("$0.00"))));
	}

	@Test
	void cancelarAlgoQueNoExisteOSinMotivoSeExplica() throws Exception {
		pedidos.enviar(UUID.randomUUID(), 0, Map.of(iman, 5), vendedor.getId());

		mvc.perform(como(admin, post("/pedidos/1/cancelar")).with(csrf())).andExpect(flash().attribute("error", containsString("motivo")));
		mvc.perform(cancelar(admin, "/pedidos/99")).andExpect(flash().attribute("error", containsString("no existe")));
		mvc.perform(cancelar(admin, "/ventas/99")).andExpect(flash().attribute("error", containsString("no existe")));

		assertThat(pedidos.obtener(1).isEnCamino()).isTrue();
	}

	@Test
	void elResumenVacioYConPedidoAtrasadoSeMuestran() throws Exception {
		mvc.perform(como(admin, get("/resumen"))).andExpect(status().isOk()).andExpect(content().string(allOf(
				containsString("Hoy todavía no hay ventas"), containsString("La tienda está surtida"), containsString("No hay pedidos en camino"))));

		pedidos.enviar(UUID.randomUUID(), 0, Map.of(iman, 5), vendedor.getId());
		escenario.jdbc().sql("update pedido set creado_en = now() - interval '10 days'").update();

		mvc.perform(como(admin, get("/resumen"))).andExpect(content().string(containsString("Debía llegar el")));
	}

	private MockHttpServletRequestBuilder ciclo(String cobertura, String entrega, String seguridad) {
		return como(admin, post("/ciclo")).with(csrf()).param("diasCobertura", cobertura)
				.param("diasEntrega", entrega).param("diasSeguridad", seguridad);
	}

	private static MockHttpServletRequestBuilder cancelar(Usuario usuario, String ruta) {
		return como(usuario, post(ruta + "/cancelar")).with(csrf()).param("motivo", "<b>error</b>");
	}

	private static MockHttpServletRequestBuilder como(Usuario usuario, MockHttpServletRequestBuilder peticion) {
		return peticion.with(user(new UsuarioAutenticado(usuario)));
	}
}
