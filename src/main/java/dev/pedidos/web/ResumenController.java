package dev.pedidos.web;

import java.time.LocalDate;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import dev.pedidos.resumen.ResumenService;

@Controller
class ResumenController {

	private final ResumenService resumenes;

	ResumenController(ResumenService resumenes) {
		this.resumenes = resumenes;
	}

	@GetMapping("/resumen")
	String mostrar(Model model) {
		model.addAttribute("resumen", resumenes.preparar(LocalDate.now()));
		return "resumen";
	}
}
