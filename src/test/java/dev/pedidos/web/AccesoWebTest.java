package dev.pedidos.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import dev.pedidos.DatosDePrueba;
import dev.pedidos.DatosDePrueba.Escenario;
import dev.pedidos.PruebaIntegracion;
import dev.pedidos.usuarios.Rol;
import dev.pedidos.usuarios.Usuario;

/** Todas las sesiones pasan por el inicio de sesión real, no por un usuario simulado. */
@PruebaIntegracion
class AccesoWebTest {

	@Autowired
	private MockMvc mvc;
	@Autowired
	private Escenario escenario;

	private Usuario bodega;
	private long producto;

	@BeforeEach
	void preparar() {
		escenario.limpiar();
		Usuario admin = escenario.usuario("admin", Rol.ADMIN);
		bodega = escenario.usuario("bodega", Rol.BODEGA);
		escenario.usuario("vendedor", Rol.VENDEDOR);
		producto = escenario.producto("IMA-1", 10, 20, admin);
	}

	@ParameterizedTest(name = "{0}: admin {1}, bodega {2}, vendedor {3}")
	@CsvSource({
			"/productos,                          200, 200, 200",
			"/mi-clave,                           200, 200, 200",
			"/productos/1/movimientos,            200, 200, 403",
			"/productos/1/ajuste,                 200, 200, 403",
			"/productos/1/ajuste?ubicacion=TIENDA, 200, 403, 403",
			"/productos/nuevo,                    200, 403, 403",
			"/productos/1/editar,                 200, 403, 403",
			"/productos/importar,                 200, 403, 403",
			"/pedidos,                            200, 200, 200",
			"/pedidos/nuevo,                      200, 403, 200",
			"/resumen,                            200, 403, 403",
			"/ciclo,                              200, 403, 403",
			"/pedidos/999,                        404, 404, 404",
			"/pedidos/999/recepcion,              404, 404, 403",
			"/traspaso,                           200, 200, 403",
			"/ventas,                             200, 403, 200",
			"/ventas/nueva,                       200, 403, 200",
			"/ventas/999,                         404, 403, 404",
			"/usuarios,                           200, 403, 403",
			"/usuarios/nuevo,                     200, 403, 403",
			"/usuarios/2,                         200, 403, 403",
			"/productos/999/movimientos,          404, 404, 403",
	})
	void cadaRolVeSoloLoSuyo(String ruta, int admin, int bodega, int vendedor) throws Exception {
		mvc.perform(get(ruta).session(entrar("admin"))).andExpect(status().is(admin));
		mvc.perform(get(ruta).session(entrar("bodega"))).andExpect(status().is(bodega));
		mvc.perform(get(ruta).session(entrar("vendedor"))).andExpect(status().is(vendedor));
	}

	@ParameterizedTest
	@ValueSource(strings = { "/productos", "/usuarios", "/productos/1/ajuste", "/ruta-que-no-existe" })
	void sinSesionSePideEntrar(String ruta) throws Exception {
		mvc.perform(get(ruta)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/entrar"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "/", "/app.js", "/base.css", "/ejemplo.csv", "/entrar", "/v3/api-docs" })
	void laCalculadoraSigueSiendoPublica(String ruta) throws Exception {
		mvc.perform(get(ruta)).andExpect(status().isOk());
	}

	@Test
	void elUsuarioNoDistingueMayusculasYLaClaveSi() throws Exception {
		mvc.perform(entrada("Bodega", DatosDePrueba.CLAVE)).andExpect(authenticated().withUsername("bodega"));
		mvc.perform(entrada("bodega", DatosDePrueba.CLAVE.toUpperCase())).andExpect(unauthenticated())
				.andExpect(redirectedUrl("/entrar?error"));
		mvc.perform(entrada("nadie", DatosDePrueba.CLAVE)).andExpect(unauthenticated())
				.andExpect(redirectedUrl("/entrar?error"));
	}

	@Test
	void bodegaAjustaSuSaldoPeroNoElDeTienda() throws Exception {
		MockHttpSession sesion = entrar("bodega");

		mvc.perform(ajuste("BODEGA", 20, 18).session(sesion).with(csrf()))
				.andExpect(redirectedUrl("/productos/1/movimientos"));
		mvc.perform(ajuste("TIENDA", 10, 0).session(sesion).with(csrf())).andExpect(status().isForbidden());

		assertThat(escenario.saldo(producto, "BODEGA")).isEqualTo(18);
		assertThat(escenario.saldo(producto, "TIENDA")).isEqualTo(10);
	}

	@Test
	void unaPeticionSinTokenCsrfNoCambiaNada() throws Exception {
		mvc.perform(ajuste("BODEGA", 20, 0).session(entrar("bodega"))).andExpect(status().isForbidden());

		assertThat(escenario.saldo(producto, "BODEGA")).isEqualTo(20);
	}

	@Test
	void unConteoViejoMuestraElSaldoNuevo() throws Exception {
		mvc.perform(ajuste("BODEGA", 25, 24).session(entrar("bodega")).with(csrf()))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("cambió de 25 a 20")))
				.andExpect(content().string(containsString("name=\"saldoVisto\" value=\"20\"")));
	}

	@Test
	void desactivarAUnUsuarioCierraSuSesionYLeImpideEntrar() throws Exception {
		MockHttpSession sesionBodega = entrar("bodega");
		mvc.perform(get("/productos").session(sesionBodega)).andExpect(status().isOk());

		mvc.perform(post("/usuarios/" + bodega.getId()).session(entrar("admin")).with(csrf())
						.param("nombre", "Bodega").param("rol", "BODEGA").param("_activo", "on"))
				.andExpect(redirectedUrl("/usuarios"));

		mvc.perform(get("/productos").session(sesionBodega)).andExpect(redirectedUrl("/entrar?vencida"));
		mvc.perform(entrada("bodega", DatosDePrueba.CLAVE)).andExpect(unauthenticated());
	}

	@Test
	void unAdministradorNoPuedeQuitarseElAcceso() throws Exception {
		mvc.perform(post("/usuarios/1").session(entrar("admin")).with(csrf())
						.param("nombre", "Admin").param("rol", "VENDEDOR").param("activo", "true"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("No puedes cambiar tu propio rol")));

		mvc.perform(get("/usuarios").session(entrar("admin"))).andExpect(status().isOk());
	}

	@Test
	void creaUsuariosYExplicaLosErrores() throws Exception {
		MockHttpSession admin = entrar("admin");

		mvc.perform(nuevoUsuario("ana.lopez", "una-clave-larga").session(admin)).andExpect(redirectedUrl("/usuarios"));
		mvc.perform(entrada("ana.lopez", "una-clave-larga")).andExpect(authenticated().withRoles("VENDEDOR"));
		mvc.perform(nuevoUsuario("ANA.LOPEZ", "una-clave-larga").session(admin))
				.andExpect(content().string(containsString("ya existe")));
		mvc.perform(nuevoUsuario("otra", "corta").session(admin))
				.andExpect(content().string(containsString("al menos 10 caracteres")))
				.andExpect(content().string(not(containsString("value=\"corta\""))));
	}

	@Test
	void cambiarMiClavePideLaActualYCierraLasOtrasSesiones() throws Exception {
		MockHttpSession actual = entrar("bodega");
		MockHttpSession otra = entrar("bodega");

		mvc.perform(post("/mi-clave").session(actual).with(csrf()).param("actual", "equivocada").param("nueva", "otra-clave-larga"));
		mvc.perform(entrada("bodega", "otra-clave-larga")).andExpect(unauthenticated());

		mvc.perform(post("/mi-clave").session(actual).with(csrf()).param("actual", DatosDePrueba.CLAVE).param("nueva", "otra-clave-larga"));
		mvc.perform(entrada("bodega", "otra-clave-larga")).andExpect(authenticated());
		mvc.perform(get("/productos").session(actual)).andExpect(status().isOk());
		mvc.perform(get("/productos").session(otra)).andExpect(redirectedUrl("/entrar?vencida"));
	}

	@Test
	void importaUnCatalogoOExplicaPorQueNo() throws Exception {
		MockHttpSession admin = entrar("admin");
		String encabezado = "codigo,producto,precio,tienda,bodega\n";

		mvc.perform(importar("catalogo.csv", encabezado + "TAZ-1,Taza,9.50,3,4\n").session(admin))
				.andExpect(redirectedUrl("/productos"));
		mvc.perform(get("/productos").param("buscar", "taz").session(admin))
				.andExpect(content().string(containsString("TAZ-1")))
				.andExpect(content().string(containsString("$9.50")));
		mvc.perform(importar("catalogo.csv", encabezado + "TAZ-2,Taza,9.5055,1.5,4\n").session(admin))
				.andExpect(status().isUnprocessableContent())
				.andExpect(content().string(containsString("Fila 2: «precio» lleva hasta 2 decimales.")))
				.andExpect(content().string(containsString("Fila 2: «tienda» debe ser un número entero.")));
		mvc.perform(importar("catalogo.pdf", "x").session(admin)).andExpect(status().isUnsupportedMediaType());
	}

	@Test
	void losDatosDelProductoSeMuestranComoTexto() throws Exception {
		MockHttpSession admin = entrar("admin");

		mvc.perform(post("/productos/nuevo").session(admin).with(csrf())
				.param("codigo", "X").param("nombre", "<script>alert(1)</script>").param("precio", "1"))
				.andExpect(redirectedUrl("/productos"));

		mvc.perform(get("/productos").session(admin)).andExpect(content().string(not(containsString("<script>alert"))));
	}

	@Test
	void unPrecioInvalidoSeExplicaEnElFormulario() throws Exception {
		mvc.perform(post("/productos/nuevo").session(entrar("admin")).with(csrf())
						.param("codigo", "X").param("nombre", "Taza").param("precio", "abc"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Escribe un precio válido")));
	}

	private MockHttpSession entrar(String usuario) throws Exception {
		return (MockHttpSession) mvc.perform(entrada(usuario, DatosDePrueba.CLAVE))
				.andExpect(redirectedUrl("/productos"))
				.andReturn().getRequest().getSession(false);
	}

	private static RequestBuilder entrada(String usuario, String clave) {
		return formLogin("/entrar").userParameter("usuario").passwordParam("clave").user(usuario).password(clave);
	}

	private MockHttpServletRequestBuilder ajuste(String ubicacion, int visto, int conteo) {
		return post("/productos/" + producto + "/ajuste").param("ubicacion", ubicacion)
				.param("saldoVisto", String.valueOf(visto)).param("conteo", String.valueOf(conteo)).param("motivo", "Conteo");
	}

	private static MockHttpServletRequestBuilder nuevoUsuario(String usuario, String clave) {
		return post("/usuarios/nuevo").with(csrf())
				.param("usuario", usuario).param("nombre", "Ana").param("clave", clave).param("rol", "VENDEDOR");
	}

	private static MockMultipartHttpServletRequestBuilder importar(String nombre, String contenido) {
		var peticion = multipart("/productos/importar");
		peticion.file(new MockMultipartFile("archivo", nombre, null, contenido.getBytes(StandardCharsets.UTF_8)));
		peticion.with(csrf());
		return peticion;
	}
}
