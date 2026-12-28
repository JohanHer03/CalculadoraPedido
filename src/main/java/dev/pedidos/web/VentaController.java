package dev.pedidos.web;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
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
import dev.pedidos.inventario.InventarioService;
import dev.pedidos.seguridad.UsuarioAutenticado;
import dev.pedidos.ventas.VentaService;
import jakarta.validation.Valid;

@Controller
@RequestMapping("/ventas")
class VentaController {

	private static final int RESULTADOS = 20;
	private static final int POR_PAGINA = 50;
	private static final String CANTIDAD_INVALIDA = "Escribe cantidades enteras, de 1 a 9,999.";

	private final VentaService ventas;
	private final InventarioService inventario;
	private final VentaEnCurso enCurso;

	VentaController(VentaService ventas, InventarioService inventario, VentaEnCurso enCurso) {
		this.ventas = ventas;
		this.inventario = inventario;
		this.enCurso = enCurso;
	}

	@GetMapping("/nueva")
	String nueva(@RequestParam(defaultValue = "") String buscar, Model model) {
		model.addAttribute("buscar", buscar);
		model.addAttribute("existencias", inventario.buscar(buscar, false, PageRequest.of(0, RESULTADOS)));
		model.addAttribute("clave", enCurso.clave());
		model.addAttribute("cotizacion", ventas.cotizar(enCurso.cantidades()));
		return "ventas/nueva";
	}

	/** Guarda las cantidades escritas y, si se pidió, agrega o quita un producto. */
	@PostMapping("/nueva")
	String cambiar(@Valid @ModelAttribute("formulario") FormularioVenta formulario, BindingResult errores,
			@RequestParam Optional<Long> agregar, @RequestParam Optional<Long> quitar,
			@RequestParam(defaultValue = "") String buscar, RedirectAttributes redireccion) {
		quitar.ifPresent(enCurso::quitar);
		if (errores.hasErrors() && quitar.isEmpty()) {
			return volver(buscar, CANTIDAD_INVALIDA, redireccion);
		}
		if (!errores.hasErrors()) {
			enCurso.cambiar(formulario.getCantidades());
		}
		if (agregar.isPresent()) {
			inventario.obtener(agregar.get());
			try {
				enCurso.agregar(agregar.get());
			}
			catch (ReglaNegocioException ex) {
				return volver(buscar, ex.getMessage(), redireccion);
			}
		}
		return volver(buscar, null, redireccion);
	}

	@PostMapping("/nueva/cobrar")
	String cobrar(@Valid @ModelAttribute("formulario") FormularioVenta formulario, BindingResult errores,
			@RequestParam(defaultValue = "") String buscar, @AuthenticationPrincipal UsuarioAutenticado usuario,
			RedirectAttributes redireccion) {
		if (errores.hasErrors()) {
			return volver(buscar, CANTIDAD_INVALIDA, redireccion);
		}
		Optional<Long> yaCobrada = ventas.cobradaCon(formulario.getClave(), usuario.getId());
		if (yaCobrada.isPresent()) {
			return "redirect:/ventas/" + yaCobrada.get();
		}
		if (!formulario.getClave().equals(enCurso.clave())) {
			return volver(buscar, "La venta cambió en otra pestaña. Revísala y cobra otra vez.", redireccion);
		}
		enCurso.cambiar(formulario.getCantidades());
		try {
			long id = ventas.cobrar(formulario.getClave(), enCurso.cantidades(), formulario.getTotalVisto(), usuario.getId());
			enCurso.terminar(formulario.getClave());
			redireccion.addFlashAttribute("exito", "Venta cobrada. Las unidades ya se descontaron de tienda.");
			return "redirect:/ventas/" + id;
		}
		catch (ReglaNegocioException ex) {
			return volver(buscar, ex.getMessage(), redireccion);
		}
	}

	@GetMapping
	String listar(@RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate dia,
			@RequestParam(defaultValue = "0") int pagina, @AuthenticationPrincipal UsuarioAutenticado usuario, Model model) {
		LocalDate elegido = dia == null ? LocalDate.now() : dia;
		model.addAttribute("dia", elegido);
		model.addAttribute("delDia", ventas.delDia(elegido, usuario.esAdmin(), usuario.getId(),
				PageRequest.of(Math.clamp(pagina, 0, 100_000), POR_PAGINA)));
		model.addAttribute("zona", ZoneId.systemDefault());
		return "ventas/lista";
	}

	@GetMapping("/{id}")
	String detalle(@PathVariable long id, @AuthenticationPrincipal UsuarioAutenticado usuario, Model model) {
		model.addAttribute("venta", ventas.obtener(id, usuario.esAdmin(), usuario.getId()));
		model.addAttribute("zona", ZoneId.systemDefault());
		return "ventas/detalle";
	}

	@PostMapping("/{id}/cancelar")
	String cancelar(@PathVariable long id, @RequestParam(defaultValue = "") String motivo,
			@AuthenticationPrincipal UsuarioAutenticado usuario, RedirectAttributes redireccion) {
		try {
			ventas.cancelar(id, motivo, usuario.getId());
			redireccion.addFlashAttribute("exito", "Venta cancelada. Las unidades volvieron al saldo de tienda.");
		}
		catch (ReglaNegocioException ex) {
			redireccion.addFlashAttribute("error", ex.getMessage());
		}
		return "redirect:/ventas/{id}";
	}

	private static String volver(String buscar, String error, RedirectAttributes redireccion) {
		if (!buscar.isBlank()) {
			redireccion.addAttribute("buscar", buscar);
		}
		if (error != null) {
			redireccion.addFlashAttribute("error", error);
		}
		return "redirect:/ventas/nueva";
	}
}
