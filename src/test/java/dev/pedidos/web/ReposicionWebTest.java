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

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import dev.pedidos.DatosDePrueba.Escenario;
import dev.pedidos.PruebaIntegracion;
import dev.pedidos.seguridad.UsuarioAutenticado;
import dev.pedidos.usuarios.Rol;
import dev.pedidos.usuarios.Usuario;

@PruebaIntegracion
class ReposicionWebTest {

	@Autowired
	private MockMvc mvc;
	@Autowired
	private Escenario escenario;

	private Usuario vendedor;
	private Usuario bodega;
	private long iman;

	@BeforeEach
	void preparar() {
		escenario.limpiar();
		vendedor = escenario.usuario("vendedor", Rol.VENDEDOR);
		bodega = escenario.usuario("bodega", Rol.BODEGA);
		iman = escenario.producto("IMA-1", 10, 30, vendedor);
		escenario.producto("TAZ-1", 100, 100, vendedor);
	}

	@Test
	void elCicloCompletoVaDelPedidoALaTienda() throws Exception {
		escenario.ventaPasada(iman, 300, 30, vendedor);
		mvc.perform(como(vendedor, get("/pedidos/nuevo")))
				.andExpect(content().string(allOf(containsString("1 producto por pedir"), containsString("los últimos 30 días"),
						containsString("name=\"cantidades[" + iman + "]\" value=\"80\""), containsString("Imán TAZ-1"))));

		mvc.perform(envio(0, "80")).andExpect(redirectedUrl("/pedidos/1"));
		mvc.perform(como(bodega, get("/pedidos"))).andExpect(content().string(allOf(containsString("En camino"), containsString("Recibir"))));
		mvc.perform(como(bodega, get("/pedidos/1/recepcion")))
				.andExpect(content().string(containsString("name=\"recibidas[" + iman + "]\" value=\"80\"")));
		mvc.perform(recepcion("75")).andExpect(redirectedUrl("/pedidos/1"));
		mvc.perform(como(vendedor, get("/pedidos/1")))
				.andExpect(content().string(allOf(containsString("Recibido el"), containsString("-5"), not(containsString("Recibir pedido")))));
		mvc.perform(como(bodega, get("/traspaso")))
				.andExpect(content().string(containsString("name=\"bodegaVista[" + iman + "]\" value=\"105\"")));
		mvc.perform(traspaso("40", 105)).andExpect(redirectedUrl("/traspaso"))
				.andExpect(flash().attribute("exito", "Se pasaron 40 unidades a tienda."));

		assertThat(escenario.saldo(iman, "TIENDA")).isEqualTo(50);
		assertThat(escenario.saldo(iman, "BODEGA")).isEqualTo(65);
	}

	@Test
	void siAlguienPidioAntesConservaLoEscritoYPideRevisar() throws Exception {
		mvc.perform(envio(0, "5")).andExpect(redirectedUrl("/pedidos/1"));

		mvc.perform(envio(0, "33")).andExpect(status().isOk()).andExpect(content().string(allOf(
				containsString("Alguien envió el pedido 1"), containsString("name=\"ultimoPedido\" value=\"1\""),
				containsString("name=\"cantidades[" + iman + "]\" value=\"33\""))));

		mvc.perform(envio(1, "33")).andExpect(redirectedUrl("/pedidos/2"));
	}

	@Test
	void recibirDosVecesNoSumaOtraVez() throws Exception {
		mvc.perform(envio(0, "5"));
		mvc.perform(recepcion("5"));

		mvc.perform(recepcion("5")).andExpect(redirectedUrl("/pedidos/1"))
				.andExpect(flash().attribute("error", containsString("ya se había recibido")));
		mvc.perform(como(bodega, get("/pedidos/1/recepcion"))).andExpect(redirectedUrl("/pedidos/1"));

		assertThat(escenario.saldo(iman, "BODEGA")).isEqualTo(35);
	}

	@ParameterizedTest
	@ValueSource(strings = { "-1", "1.5", "abc", "1000000" })
	void lasCantidadesInvalidasSeExplicanYNoCambianNada(String cantidad) throws Exception {
		mvc.perform(envio(0, cantidad)).andExpect(status().isOk()).andExpect(content().string(containsString("cantidades enteras")));
		mvc.perform(traspaso(cantidad, 30)).andExpect(status().isOk()).andExpect(content().string(containsString("cantidades enteras")));
		mvc.perform(envio(0, "5")).andExpect(redirectedUrl("/pedidos/1"));
		mvc.perform(recepcion(cantidad)).andExpect(status().isOk()).andExpect(content().string(containsString("cantidades enteras")));

		assertThat(escenario.saldo(iman, "BODEGA")).isEqualTo(30);
	}

	@Test
	void unTraspasoQueNoAlcanzaLoExplica() throws Exception {
		mvc.perform(traspaso("31", 30)).andExpect(status().isOk())
				.andExpect(content().string(containsString("solo hay 30 en bodega")));

		assertThat(escenario.saldo(iman, "TIENDA")).isEqualTo(10);
	}

	@Test
	void cadaRolSoloHaceSuParteDelCiclo() throws Exception {
		mvc.perform(como(bodega, post("/pedidos/nuevo")).with(csrf())).andExpect(status().isForbidden());
		mvc.perform(envio(0, "5"));
		mvc.perform(como(vendedor, post("/pedidos/1/recepcion")).with(csrf()).param("recibidas[" + iman + "]", "5"))
				.andExpect(status().isForbidden());
		mvc.perform(como(vendedor, post("/traspaso")).with(csrf())).andExpect(status().isForbidden());
		mvc.perform(como(bodega, post("/traspaso")).param("cantidades[" + iman + "]", "1")).andExpect(status().isForbidden());

		assertThat(escenario.saldo(iman, "BODEGA")).isEqualTo(30);
	}

	private MockHttpServletRequestBuilder envio(long ultimoVisto, String cantidad) {
		return como(vendedor, post("/pedidos/nuevo")).with(csrf()).param("clave", UUID.randomUUID().toString())
				.param("ultimoPedido", String.valueOf(ultimoVisto)).param("cantidades[" + iman + "]", cantidad);
	}

	private MockHttpServletRequestBuilder recepcion(String cantidad) {
		return como(bodega, post("/pedidos/1/recepcion")).with(csrf()).param("recibidas[" + iman + "]", cantidad);
	}

	private MockHttpServletRequestBuilder traspaso(String cantidad, int vista) {
		return como(bodega, post("/traspaso")).with(csrf()).param("cantidades[" + iman + "]", cantidad)
				.param("bodegaVista[" + iman + "]", String.valueOf(vista));
	}

	private static MockHttpServletRequestBuilder como(Usuario usuario, MockHttpServletRequestBuilder peticion) {
		return peticion.with(user(new UsuarioAutenticado(usuario)));
	}
}
