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

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import dev.pedidos.DatosDePrueba.Escenario;
import dev.pedidos.PruebaIntegracion;
import dev.pedidos.seguridad.UsuarioAutenticado;
import dev.pedidos.usuarios.Rol;
import dev.pedidos.usuarios.Usuario;

/** Recorre la pantalla de venta como el navegador: envía la clave y el total que la página mostró. */
@PruebaIntegracion
class VentaWebTest {

	private static final String NUEVA = "/ventas/nueva";
	private static final String COBRAR = "/ventas/nueva/cobrar";

	@Autowired
	private MockMvc mvc;
	@Autowired
	private Escenario escenario;

	private final MockHttpSession sesion = new MockHttpSession();
	private Usuario vendedor;
	private long iman;

	@BeforeEach
	void preparar() {
		escenario.limpiar();
		vendedor = escenario.usuario("vendedor", Rol.VENDEDOR);
		iman = escenario.producto("IMA-1", 5, 20, vendedor);
	}

	@Test
	void agregaCambiaYCobra() throws Exception {
		enviar(NUEVA, "agregar", iman).andExpect(redirectedUrl(NUEVA));
		enviar(NUEVA, "cantidades[" + iman + "]", 3).andExpect(redirectedUrl(NUEVA));
		pagina().andExpect(content().string(containsString("Cobrar $10.50")));

		enviar(COBRAR, "cantidades[" + iman + "]", 3).andExpect(redirectedUrl("/ventas/1"));

		assertThat(escenario.saldo(iman, "TIENDA")).isEqualTo(2);
		mvc.perform(como(get("/ventas/1"))).andExpect(content().string(allOf(containsString("Imán IMA-1"), containsString("$10.50"))));
		mvc.perform(como(get("/ventas"))).andExpect(content().string(allOf(containsString("1 venta"), containsString("$10.50"))));
		pagina().andExpect(content().string(containsString("Agrega productos para empezar")));
	}

	@Test
	void repetirElEnvioLlevaALaMismaVenta() throws Exception {
		enviar(NUEVA, "agregar", iman);
		MockHttpServletRequestBuilder cobro = envio(COBRAR);
		mvc.perform(cobro).andExpect(redirectedUrl("/ventas/1"));
		mvc.perform(cobro).andExpect(redirectedUrl("/ventas/1"));

		assertThat(escenario.saldo(iman, "TIENDA")).isEqualTo(4);
	}

	@Test
	void cobrarConUnaCantidadSinGuardarPideRevisarElTotal() throws Exception {
		enviar(NUEVA, "agregar", iman);

		enviar(COBRAR, "cantidades[" + iman + "]", 2).andExpect(redirectedUrl(NUEVA))
				.andExpect(flash().attribute("error", containsString("cambió de $3.50 a $7.00")));

		assertThat(escenario.saldo(iman, "TIENDA")).isEqualTo(5);
		pagina().andExpect(content().string(containsString("Cobrar $7.00")));
	}

	@Test
	void avisaSiNoAlcanzaYNoCobra() throws Exception {
		enviar(NUEVA, "agregar", iman);
		enviar(NUEVA, "cantidades[" + iman + "]", 6);
		pagina().andExpect(content().string(containsString("Solo hay 5 en tienda.")));

		enviar(COBRAR, "cantidades[" + iman + "]", 6).andExpect(redirectedUrl(NUEVA))
				.andExpect(flash().attribute("error", containsString("No se cobró")));

		assertThat(escenario.saldo(iman, "TIENDA")).isEqualTo(5);
	}

	@ParameterizedTest
	@ValueSource(strings = { "0", "-1", "1.5", "abc", "", "10000", "99999999999" })
	void unaCantidadInvalidaSeExplicaYNoCambiaLaVenta(String cantidad) throws Exception {
		enviar(NUEVA, "agregar", iman);

		enviar(COBRAR, "cantidades[" + iman + "]", cantidad).andExpect(redirectedUrl(NUEVA))
				.andExpect(flash().attribute("error", containsString("cantidades enteras")));

		pagina().andExpect(content().string(containsString("Cobrar $3.50")));
		assertThat(escenario.saldo(iman, "TIENDA")).isEqualTo(5);
	}

	@Test
	void quitarFuncionaAunqueLaCantidadSeaInvalidaYConservaLaBusqueda() throws Exception {
		enviar(NUEVA, "agregar", iman);

		mvc.perform(envio(NUEVA).param("quitar", "" + iman).param("cantidades[" + iman + "]", "").param("buscar", "imán"))
				.andExpect(redirectedUrl("/ventas/nueva?buscar=im%C3%A1n"));

		pagina().andExpect(content().string(containsString("Agrega productos para empezar")));
	}

	@Test
	void unProductoAgotadoNoSeOfreceYUnoInexistenteDa404() throws Exception {
		escenario.limpiar();
		vendedor = escenario.usuario("vendedor", Rol.VENDEDOR);
		escenario.producto("AGO", 0, 9, vendedor);

		pagina().andExpect(content().string(not(containsString("name=\"agregar\""))));
		enviar(NUEVA, "agregar", 999).andExpect(status().isNotFound());
	}

	@Test
	void sinTokenCsrfNoCobra() throws Exception {
		enviar(NUEVA, "agregar", iman);

		mvc.perform(como(post(COBRAR)).param("clave", clave()).param("totalVisto", "3.50")).andExpect(status().isForbidden());

		assertThat(escenario.saldo(iman, "TIENDA")).isEqualTo(5);
	}

	@Test
	void unVendedorNoVeLaVentaDeOtroYElAdministradorSi() throws Exception {
		enviar(NUEVA, "agregar", iman);
		enviar(COBRAR, "cantidades[" + iman + "]", 1);
		Usuario otro = escenario.usuario("otro", Rol.VENDEDOR);
		Usuario admin = escenario.usuario("admin", Rol.ADMIN);

		mvc.perform(get("/ventas/1").with(user(new UsuarioAutenticado(otro)))).andExpect(status().isNotFound());
		mvc.perform(get("/ventas").with(user(new UsuarioAutenticado(otro))))
				.andExpect(content().string(containsString("No hay ventas ese día")));
		mvc.perform(get("/ventas/1").with(user(new UsuarioAutenticado(admin)))).andExpect(status().isOk());
	}

	private ResultActions pagina() throws Exception {
		return mvc.perform(como(get(NUEVA))).andExpect(status().isOk());
	}

	private ResultActions enviar(String ruta, String campo, Object valor) throws Exception {
		return mvc.perform(envio(ruta).param(campo, valor.toString()));
	}

	private MockHttpServletRequestBuilder envio(String ruta) throws Exception {
		return como(post(ruta)).with(csrf()).param("clave", clave()).param("totalVisto", oculto("totalVisto"));
	}

	private String clave() throws Exception {
		return oculto("clave");
	}

	private String oculto(String nombre) throws Exception {
		String html = pagina().andReturn().getResponse().getContentAsString();
		Matcher campo = Pattern.compile("name=\"" + nombre + "\" value=\"([^\"]*)\"").matcher(html);
		assertThat(campo.find()).as("campo %s", nombre).isTrue();
		return campo.group(1);
	}

	private MockHttpServletRequestBuilder como(MockHttpServletRequestBuilder peticion) {
		return peticion.session(sesion).with(user(new UsuarioAutenticado(vendedor)));
	}
}
