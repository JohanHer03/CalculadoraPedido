package dev.pedidos.web;

import java.io.IOException;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import dev.pedidos.archivo.ArchivoInvalidoException;
import dev.pedidos.archivo.FormatoNoSoportadoException;
import dev.pedidos.archivo.LectorCatalogo;
import dev.pedidos.inventario.InventarioService;
import dev.pedidos.inventario.ResultadoImportacion;
import dev.pedidos.seguridad.UsuarioAutenticado;

@Controller
@RequestMapping("/productos/importar")
class ImportacionController {

	private static final String VISTA = "productos/importar";

	private final LectorCatalogo lector;
	private final InventarioService inventario;

	ImportacionController(LectorCatalogo lector, InventarioService inventario) {
		this.lector = lector;
		this.inventario = inventario;
	}

	@GetMapping
	String mostrar() {
		return VISTA;
	}

	@PostMapping
	String importar(@RequestParam MultipartFile archivo, @AuthenticationPrincipal UsuarioAutenticado usuario,
			RedirectAttributes redireccion) throws IOException {
		ResultadoImportacion resultado = inventario.importar(
				lector.leer(archivo.getOriginalFilename(), archivo.getBytes()), usuario.getId());
		redireccion.addFlashAttribute("exito", "Importación lista: %d productos nuevos y %d actualizados."
				.formatted(resultado.nuevos(), resultado.actualizados()));
		return "redirect:/productos";
	}

	@ExceptionHandler
	@ResponseStatus(HttpStatus.UNPROCESSABLE_CONTENT)
	String archivoInvalido(ArchivoInvalidoException ex, Model model) {
		model.addAttribute("errores", ex.errores());
		return conError(ex.getMessage(), model);
	}

	@ExceptionHandler
	@ResponseStatus(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
	String formatoNoSoportado(FormatoNoSoportadoException ex, Model model) {
		return conError(ex.getMessage(), model);
	}

	@ExceptionHandler
	@ResponseStatus(HttpStatus.CONTENT_TOO_LARGE)
	String demasiadoGrande(MaxUploadSizeExceededException ex, Model model) {
		return conError("El archivo puede pesar hasta 5 MB.", model);
	}

	@ExceptionHandler
	@ResponseStatus(HttpStatus.CONFLICT)
	String importacionSimultanea(DataIntegrityViolationException ex, Model model) {
		return conError("Alguien agregó los mismos productos al mismo tiempo. No se guardó nada: inténtalo otra vez.", model);
	}

	private static String conError(String mensaje, Model model) {
		model.addAttribute("error", mensaje);
		return VISTA;
	}
}
