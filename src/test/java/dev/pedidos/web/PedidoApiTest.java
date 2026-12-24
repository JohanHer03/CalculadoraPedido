package dev.pedidos.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItems;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import dev.pedidos.PruebaIntegracion;

@PruebaIntegracion
class PedidoApiTest {

	private static final String RUTA = "/api/v1/pedidos/calculo";
	private static final String CSV = "codigo,producto,ventas,stock\n001,Arroz,300,40\n002,Sal,0,5\n";

	@Autowired
	private MockMvc mvc;

	@Test
	void calculaConLosValoresPredeterminados() throws Exception {
		mvc.perform(multipart(RUTA).file(archivo("ventas.csv", CSV)))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("\"stock\":40,")))
				.andExpect(jsonPath("$.parametros.diasVenta").value(30))
				.andExpect(jsonPath("$.parametros.diasCobertura").value(7))
				.andExpect(jsonPath("$.parametros.diasEntrega").value(2))
				.andExpect(jsonPath("$.parametros.diasSeguridad").value(3))
				.andExpect(jsonPath("$.resumen.productos").value(2))
				.andExpect(jsonPath("$.resumen.productosPorPedir").value(1))
				.andExpect(jsonPath("$.resumen.unidadesPorPedir").value(80))
				.andExpect(jsonPath("$.lineas[0].codigo").value("001"))
				.andExpect(jsonPath("$.lineas[0].ventaDiaria").value(10.0))
				.andExpect(jsonPath("$.lineas[0].cantidad").value(80))
				.andExpect(jsonPath("$.lineas[0].estado").value("PEDIR"))
				.andExpect(jsonPath("$.lineas[1].diasInventario").isEmpty())
				.andExpect(jsonPath("$.lineas[1].estado").value("SIN_VENTAS"));
	}

	@Test
	void usaLosParametrosRecibidos() throws Exception {
		mvc.perform(multipart(RUTA).file(archivo("ventas.csv", CSV))
						.param("diasVenta", "15").param("diasCobertura", "10").param("diasEntrega", "1").param("diasSeguridad", "0"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.lineas[0].cantidad").value(180));
	}

	@Test
	void devuelveLosErroresPorFila() throws Exception {
		mvc.perform(multipart(RUTA).file(archivo("ventas.csv", CSV + "003,Pan,x,1\n")))
				.andExpect(status().isUnprocessableContent())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.detail").value("Hay 1 dato por corregir en el archivo."))
				.andExpect(jsonPath("$.errores[0].fila").value(4))
				.andExpect(jsonPath("$.errores[0].mensaje").value(containsString("ventas")));
	}

	@Test
	void rechazaParametrosFueraDeRango() throws Exception {
		mvc.perform(multipart(RUTA).file(archivo("ventas.csv", CSV)).param("diasCobertura", "0"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("diasCobertura")));
	}

	@Test
	void rechazaUnaPeticionSinArchivo() throws Exception {
		mvc.perform(multipart(RUTA))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Falta el archivo"));
	}

	@Test
	void rechazaOtrosFormatos() throws Exception {
		mvc.perform(multipart(RUTA).file(archivo("ventas.pdf", CSV)))
				.andExpect(status().isUnsupportedMediaType())
				.andExpect(jsonPath("$.detail").value(containsString(".xlsx")));
	}

	@Test
	void publicaElContratoOpenApi() throws Exception {
		mvc.perform(get("/v3/api-docs"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.paths['" + RUTA + "'].post.responses.keys()")
						.value(hasItems("200", "400", "413", "415", "422")));
	}

	private static MockMultipartFile archivo(String nombre, String contenido) {
		return new MockMultipartFile("archivo", nombre, null, contenido.getBytes(StandardCharsets.UTF_8));
	}
}
