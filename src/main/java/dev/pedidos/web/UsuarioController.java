package dev.pedidos.web;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import dev.pedidos.ReglaNegocioException;
import dev.pedidos.seguridad.Sesiones;
import dev.pedidos.seguridad.UsuarioAutenticado;
import dev.pedidos.usuarios.Rol;
import dev.pedidos.usuarios.Usuario;
import dev.pedidos.usuarios.UsuarioService;
import jakarta.validation.Valid;

@Controller
@RequestMapping("/usuarios")
class UsuarioController {

	private final UsuarioService usuarios;
	private final Sesiones sesiones;

	UsuarioController(UsuarioService usuarios, Sesiones sesiones) {
		this.usuarios = usuarios;
		this.sesiones = sesiones;
	}

	@ModelAttribute("roles")
	Rol[] roles() {
		return Rol.values();
	}

	@GetMapping
	String listar(Model model) {
		model.addAttribute("usuarios", usuarios.listar());
		return "usuarios/lista";
	}

	@GetMapping("/nuevo")
	String nuevo(Model model) {
		model.addAttribute("formulario", new FormularioUsuario());
		return "usuarios/formulario";
	}

	@PostMapping("/nuevo")
	String crear(@Valid @ModelAttribute("formulario") FormularioUsuario formulario, BindingResult errores,
			RedirectAttributes redireccion) {
		if (!errores.hasErrors()) {
			try {
				Usuario usuario = usuarios.crear(formulario.getUsuario(), formulario.getNombre(), formulario.getClave(), formulario.getRol());
				redireccion.addFlashAttribute("exito", "Se creó el usuario «%s».".formatted(usuario.getUsuario()));
				return "redirect:/usuarios";
			}
			catch (ReglaNegocioException ex) {
				errores.reject("regla", ex.getMessage());
			}
		}
		return "usuarios/formulario";
	}

	@GetMapping("/{id}")
	String editar(@PathVariable long id, Model model) {
		Usuario usuario = usuarios.obtener(id);
		FormularioUsuario formulario = new FormularioUsuario();
		formulario.setUsuario(usuario.getUsuario());
		formulario.setNombre(usuario.getNombre());
		formulario.setRol(usuario.getRol());
		formulario.setActivo(usuario.isActivo());
		model.addAttribute("formulario", formulario);
		return "usuarios/formulario";
	}

	@PostMapping("/{id}")
	String guardar(@PathVariable long id, @Valid @ModelAttribute("formulario") FormularioUsuario formulario,
			BindingResult errores, @AuthenticationPrincipal UsuarioAutenticado actor, RedirectAttributes redireccion) {
		if (!errores.hasErrors()) {
			try {
				Usuario usuario = usuarios.actualizar(id, formulario.getNombre(), formulario.getRol(), formulario.isActivo(), actor.getId());
				if (id != actor.getId()) {
					sesiones.cerrarTodas(usuario.getUsuario());
				}
				redireccion.addFlashAttribute("exito", "Se guardó el usuario «%s».".formatted(usuario.getUsuario()));
				return "redirect:/usuarios";
			}
			catch (ReglaNegocioException ex) {
				errores.reject("regla", ex.getMessage());
			}
		}
		return "usuarios/formulario";
	}

	@PostMapping("/{id}/clave")
	String restablecerClave(@PathVariable long id, @RequestParam String clave, RedirectAttributes redireccion) {
		try {
			Usuario usuario = usuarios.restablecerClave(id, clave);
			sesiones.cerrarTodas(usuario.getUsuario());
			redireccion.addFlashAttribute("exito", "Contraseña nueva para «%s». Sus sesiones se cerraron.".formatted(usuario.getUsuario()));
			return "redirect:/usuarios";
		}
		catch (ReglaNegocioException ex) {
			redireccion.addFlashAttribute("error", ex.getMessage());
			return "redirect:/usuarios/{id}";
		}
	}
}
