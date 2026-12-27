package dev.pedidos.web;

import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import dev.pedidos.ReglaNegocioException;
import dev.pedidos.inventario.InventarioService;
import dev.pedidos.seguridad.UsuarioAutenticado;
import jakarta.validation.Valid;

@Controller
@RequestMapping("/traspaso")
class TraspasoController {

	private static final int POR_PAGINA = 50;

	private final InventarioService inventario;

	TraspasoController(InventarioService inventario) {
		this.inventario = inventario;
	}

	@GetMapping
	String preparar(@RequestParam(defaultValue = "") String buscar, @RequestParam(defaultValue = "0") int pagina, Model model) {
		model.addAttribute("formulario", new FormularioTraspaso());
		return mostrar(buscar, pagina, model);
	}

	@PostMapping
	String traspasar(@Valid @ModelAttribute("formulario") FormularioTraspaso formulario, BindingResult errores,
			@RequestParam(defaultValue = "") String buscar, @RequestParam(defaultValue = "0") int pagina,
			@AuthenticationPrincipal UsuarioAutenticado usuario, Model model, RedirectAttributes redireccion) {
		if (errores.hasErrors()) {
			errores.reject("cantidades", "Escribe cantidades enteras, de 0 a 999,999.");
		}
		else {
			try {
				int unidades = inventario.traspasarATienda(formulario.getCantidades(), formulario.getBodegaVista(), usuario.getId());
				redireccion.addFlashAttribute("exito", unidades == 1 ? "Se pasó 1 unidad a tienda."
						: "Se pasaron %,d unidades a tienda.".formatted(unidades));
				return "redirect:/traspaso";
			}
			catch (ReglaNegocioException ex) {
				errores.reject("regla", ex.getMessage());
			}
		}
		return mostrar(buscar, pagina, model);
	}

	private String mostrar(String buscar, int pagina, Model model) {
		model.addAttribute("buscar", buscar);
		model.addAttribute("existencias", inventario.disponiblesParaTraspaso(buscar,
				PageRequest.of(Math.clamp(pagina, 0, 100_000), POR_PAGINA)));
		return "traspaso";
	}
}
