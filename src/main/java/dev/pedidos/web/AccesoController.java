package dev.pedidos.web;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import dev.pedidos.ReglaNegocioException;
import dev.pedidos.seguridad.Sesiones;
import dev.pedidos.seguridad.UsuarioAutenticado;
import dev.pedidos.usuarios.UsuarioService;
import jakarta.servlet.http.HttpSession;

@Controller
class AccesoController {

	private final UsuarioService usuarios;
	private final Sesiones sesiones;

	AccesoController(UsuarioService usuarios, Sesiones sesiones) {
		this.usuarios = usuarios;
		this.sesiones = sesiones;
	}

	@GetMapping("/entrar")
	String entrar(@AuthenticationPrincipal UsuarioAutenticado usuario) {
		return usuario == null ? "entrar" : "redirect:/productos";
	}

	@GetMapping("/mi-clave")
	String miClave() {
		return "mi-clave";
	}

	@PostMapping("/mi-clave")
	String cambiarMiClave(@RequestParam String actual, @RequestParam String nueva,
			@AuthenticationPrincipal UsuarioAutenticado usuario, HttpSession sesion, RedirectAttributes redireccion) {
		try {
			usuarios.cambiarClavePropia(usuario.getId(), actual, nueva);
			sesiones.cerrarOtras(usuario.getUsername(), sesion.getId());
			redireccion.addFlashAttribute("exito", "Tu contraseña cambió. Se cerraron tus otras sesiones.");
		}
		catch (ReglaNegocioException ex) {
			redireccion.addFlashAttribute("error", ex.getMessage());
		}
		return "redirect:/mi-clave";
	}
}
