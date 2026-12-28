package dev.pedidos.web;

import java.time.ZoneId;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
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
import dev.pedidos.reposicion.PedidoEnviado;
import dev.pedidos.reposicion.PedidoService;
import dev.pedidos.reposicion.Sugerencia;
import dev.pedidos.seguridad.UsuarioAutenticado;
import jakarta.validation.Valid;

/** Pedidos al proveedor dentro del sistema. La calculadora pública con archivos está en {@link PedidoController}. */
@Controller
@RequestMapping("/pedidos")
class ReposicionController {

	private static final int POR_PAGINA = 50;
	private static final String CANTIDAD_INVALIDA = "Escribe cantidades enteras, de 0 a 999,999.";

	private final PedidoService pedidos;

	ReposicionController(PedidoService pedidos) {
		this.pedidos = pedidos;
	}

	@GetMapping
	String listar(@RequestParam(defaultValue = "0") int pagina, Model model) {
		model.addAttribute("pedidos", pedidos.listar(PageRequest.of(Math.clamp(pagina, 0, 100_000), POR_PAGINA)));
		model.addAttribute("zona", ZoneId.systemDefault());
		return "pedidos/lista";
	}

	@GetMapping("/nuevo")
	String nuevo(Model model) {
		Sugerencia sugerencia = pedidos.sugerir();
		FormularioPedido formulario = new FormularioPedido();
		formulario.setClave(UUID.randomUUID());
		sugerencia.porPedir().forEach(linea -> formulario.getCantidades()
				.put(linea.existencia().getProducto().getId(), Math.toIntExact(linea.cantidad())));
		model.addAttribute("formulario", formulario);
		return mostrarNuevo(formulario, sugerencia, model);
	}

	@PostMapping("/nuevo")
	String enviar(@Valid @ModelAttribute("formulario") FormularioPedido formulario, BindingResult errores,
			@AuthenticationPrincipal UsuarioAutenticado usuario, Model model, RedirectAttributes redireccion) {
		if (errores.hasErrors()) {
			errores.reject("cantidades", CANTIDAD_INVALIDA);
		}
		else {
			try {
				long id = pedidos.enviar(formulario.getClave(), formulario.getUltimoPedido(), formulario.getCantidades(),
						usuario.getId());
				redireccion.addFlashAttribute("exito", "Pedido enviado. Bodega lo recibirá cuando llegue.");
				return "redirect:/pedidos/" + id;
			}
			catch (ReglaNegocioException ex) {
				errores.reject("regla", ex.getMessage());
			}
		}
		return mostrarNuevo(formulario, pedidos.sugerir(), model);
	}

	@GetMapping("/{id}")
	String detalle(@PathVariable long id, @AuthenticationPrincipal UsuarioAutenticado usuario, Model model) {
		PedidoEnviado pedido = pedidos.obtener(id);
		model.addAttribute("pedido", pedido);
		model.addAttribute("puedeCancelar", pedido.isEnCamino()
				&& (usuario.esAdmin() || pedido.getUsuario().getId() == usuario.getId()));
		model.addAttribute("zona", ZoneId.systemDefault());
		return "pedidos/detalle";
	}

	@PostMapping("/{id}/cancelar")
	String cancelar(@PathVariable long id, @RequestParam(defaultValue = "") String motivo,
			@AuthenticationPrincipal UsuarioAutenticado usuario, RedirectAttributes redireccion) {
		try {
			pedidos.cancelar(id, motivo, usuario.esAdmin(), usuario.getId());
			redireccion.addFlashAttribute("exito", "Pedido cancelado. Avisa al proveedor si ya lo tenía.");
		}
		catch (ReglaNegocioException ex) {
			redireccion.addFlashAttribute("error", ex.getMessage());
		}
		return "redirect:/pedidos/{id}";
	}

	@GetMapping("/{id}/recepcion")
	String prepararRecepcion(@PathVariable long id, Model model) {
		PedidoEnviado pedido = pedidos.obtener(id);
		if (!pedido.isEnCamino()) {
			return "redirect:/pedidos/" + id;
		}
		FormularioRecepcion formulario = new FormularioRecepcion();
		pedido.getLineas().forEach(linea -> formulario.getRecibidas().put(linea.getProducto().getId(), linea.getCantidad()));
		model.addAttribute("formulario", formulario);
		model.addAttribute("pedido", pedido);
		return "pedidos/recepcion";
	}

	@PostMapping("/{id}/recepcion")
	String recibir(@PathVariable long id, @Valid @ModelAttribute("formulario") FormularioRecepcion formulario,
			BindingResult errores, @AuthenticationPrincipal UsuarioAutenticado usuario, Model model,
			RedirectAttributes redireccion) {
		if (errores.hasErrors()) {
			errores.reject("cantidades", CANTIDAD_INVALIDA + " Si un producto no llegó, escribe 0.");
		}
		else {
			try {
				pedidos.recibir(id, formulario.getRecibidas(), usuario.getId());
				redireccion.addFlashAttribute("exito", "Pedido recibido. Las unidades ya están en el saldo de bodega.");
				return "redirect:/pedidos/{id}";
			}
			catch (ReglaNegocioException ex) {
				errores.reject("regla", ex.getMessage());
			}
		}
		PedidoEnviado pedido = pedidos.obtener(id);
		if (!pedido.isEnCamino()) {
			redireccion.addFlashAttribute("error", pedido.avisoDeCierre());
			return "redirect:/pedidos/{id}";
		}
		model.addAttribute("pedido", pedido);
		return "pedidos/recepcion";
	}

	private static String mostrarNuevo(FormularioPedido formulario, Sugerencia sugerencia, Model model) {
		formulario.setUltimoPedido(sugerencia.ultimoPedido());
		model.addAttribute("sugerencia", sugerencia);
		return "pedidos/nuevo";
	}
}
