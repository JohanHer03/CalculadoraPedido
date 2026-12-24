package dev.pedidos.web;

import java.io.IOException;

import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import dev.pedidos.archivo.LectorProductos;
import dev.pedidos.calculo.CalculadoraPedido;
import dev.pedidos.calculo.Parametros;
import dev.pedidos.calculo.Pedido;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@RestController
@RequestMapping("/api/v1/pedidos")
@Tag(name = "Pedidos")
class PedidoController {

	private final LectorProductos lector;
	private final CalculadoraPedido calculadora;

	PedidoController(LectorProductos lector, CalculadoraPedido calculadora) {
		this.lector = lector;
		this.calculadora = calculadora;
	}

	@PostMapping(path = "/calculo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Calcula el pedido sugerido", description = "No guarda el archivo ni el resultado.")
	@ApiResponse(responseCode = "200", description = "Pedido calculado, en el orden del archivo")
	@ApiResponse(responseCode = "400", description = "Falta el archivo o un parámetro está fuera de rango",
			content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "413", description = "El archivo pesa más de 5 MB",
			content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "415", description = "El archivo no es .csv ni .xlsx",
			content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "422", description = "El contenido tiene errores; «errores» indica fila y motivo",
			content = @Content(mediaType = "application/problem+json", schema = @Schema(implementation = ProblemDetail.class)))
	Pedido calcular(
			@Parameter(description = "Reporte .csv o .xlsx con las columnas codigo, producto, ventas y stock")
			@RequestPart("archivo") MultipartFile archivo,
			@Parameter(description = "Días que abarcan las ventas del reporte")
			@RequestParam(defaultValue = "30") @Min(1) @Max(365) int diasVenta,
			@Parameter(description = "Días entre un pedido y el siguiente")
			@RequestParam(defaultValue = "7") @Min(1) @Max(365) int diasCobertura,
			@Parameter(description = "Días que tarda en llegar el pedido")
			@RequestParam(defaultValue = "2") @Min(0) @Max(365) int diasEntrega,
			@Parameter(description = "Días de venta que se guardan como stock de seguridad")
			@RequestParam(defaultValue = "3") @Min(0) @Max(365) int diasSeguridad) throws IOException {
		return calculadora.calcular(
				lector.leer(archivo.getOriginalFilename(), archivo.getBytes()),
				new Parametros(diasVenta, diasCobertura, diasEntrega, diasSeguridad));
	}
}
