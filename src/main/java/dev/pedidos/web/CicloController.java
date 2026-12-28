package dev.pedidos.web;

import java.time.ZoneId;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import dev.pedidos.reposicion.Ciclo;
import dev.pedidos.reposicion.CicloService;
import dev.pedidos.seguridad.UsuarioAutenticado;
import jakarta.validation.Valid;

@Controller
@RequestMapping("/ciclo")
class CicloController {

	private final CicloService ciclos;

	CicloController(CicloService ciclos) {
		this.ciclos = ciclos;
	}

	@GetMapping
	String editar(Model model) {
		Ciclo vigente = ciclos.vigente();
		model.addAttribute("formulario", FormularioCiclo.de(vigente));
		return mostrar(vigente, model);
	}

	@PostMapping
	String guardar(@Valid @ModelAttribute("formulario") FormularioCiclo formulario, BindingResult errores,
			@AuthenticationPrincipal UsuarioAutenticado usuario, Model model, RedirectAttributes redireccion) {
		if (errores.hasErrors()) {
			return mostrar(ciclos.vigente(), model);
		}
		ciclos.cambiar(formulario.getDiasCobertura(), formulario.getDiasEntrega(), formulario.getDiasSeguridad(), usuario.getId());
		redireccion.addFlashAttribute("exito", "Días guardados. Se usan desde el siguiente pedido.");
		return "redirect:/ciclo";
	}

	private static String mostrar(Ciclo vigente, Model model) {
		model.addAttribute("vigente", vigente);
		model.addAttribute("zona", ZoneId.systemDefault());
		return "ciclo";
	}
}
