package dev.pedidos.web;

import java.time.ZoneId;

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
import dev.pedidos.inventario.Existencia;
import dev.pedidos.inventario.InventarioService;
import dev.pedidos.inventario.Producto;
import dev.pedidos.inventario.Ubicacion;
import dev.pedidos.seguridad.UsuarioAutenticado;
import jakarta.validation.Valid;

@Controller
@RequestMapping("/productos")
class ProductoController {

	private static final int POR_PAGINA = 50;

	private final InventarioService inventario;

	ProductoController(InventarioService inventario) {
		this.inventario = inventario;
	}

	@GetMapping
	String listar(@RequestParam(defaultValue = "") String buscar, @RequestParam(defaultValue = "false") boolean inactivos,
			@RequestParam(defaultValue = "0") int pagina, Model model) {
		model.addAttribute("existencias", inventario.buscar(buscar, inactivos, pagina(pagina)));
		model.addAttribute("buscar", buscar);
		model.addAttribute("inactivos", inactivos);
		return "productos/lista";
	}

	@GetMapping("/nuevo")
	String nuevo(Model model) {
		model.addAttribute("formulario", new FormularioProducto());
		return "productos/formulario";
	}

	@PostMapping("/nuevo")
	String crear(@Valid @ModelAttribute("formulario") FormularioProducto formulario, BindingResult errores,
			RedirectAttributes redireccion) {
		if (!errores.hasErrors()) {
			try {
				Producto producto = inventario.crear(formulario.getCodigo(), formulario.getNombre(), formulario.getPrecio());
				redireccion.addFlashAttribute("exito", "Se agregó «%s» con saldo en cero.".formatted(producto.getNombre()));
				return "redirect:/productos";
			}
			catch (ReglaNegocioException ex) {
				errores.rejectValue("codigo", "regla", ex.getMessage());
			}
		}
		return "productos/formulario";
	}

	@GetMapping("/{id}/editar")
	String editar(@PathVariable long id, Model model) {
		Producto producto = inventario.obtener(id).getProducto();
		FormularioProducto formulario = new FormularioProducto();
		formulario.setCodigo(producto.getCodigo());
		formulario.setNombre(producto.getNombre());
		formulario.setPrecio(producto.getPrecio());
		formulario.setActivo(producto.isActivo());
		model.addAttribute("formulario", formulario);
		return "productos/formulario";
	}

	@PostMapping("/{id}/editar")
	String guardar(@PathVariable long id, @Valid @ModelAttribute("formulario") FormularioProducto formulario,
			BindingResult errores, RedirectAttributes redireccion) {
		if (!errores.hasErrors()) {
			try {
				inventario.editar(id, formulario.getNombre(), formulario.getPrecio(), formulario.isActivo());
				redireccion.addFlashAttribute("exito", "Se guardó «%s».".formatted(formulario.getNombre()));
				return "redirect:/productos";
			}
			catch (ReglaNegocioException ex) {
				errores.reject("regla", ex.getMessage());
			}
		}
		return "productos/formulario";
	}

	@GetMapping("/{id}/ajuste")
	String prepararAjuste(@PathVariable long id, @RequestParam(defaultValue = "BODEGA") Ubicacion ubicacion, Model model) {
		Existencia existencia = inventario.obtenerParaAjuste(id, ubicacion);
		FormularioAjuste formulario = new FormularioAjuste();
		formulario.setSaldoVisto(existencia.saldo(ubicacion));
		model.addAttribute("formulario", formulario);
		return mostrarAjuste(existencia, ubicacion, model);
	}

	@PostMapping("/{id}/ajuste")
	String ajustar(@PathVariable long id, @RequestParam Ubicacion ubicacion,
			@Valid @ModelAttribute("formulario") FormularioAjuste formulario, BindingResult errores,
			@AuthenticationPrincipal UsuarioAutenticado usuario, Model model, RedirectAttributes redireccion) {
		if (!errores.hasErrors()) {
			try {
				inventario.ajustar(id, ubicacion, formulario.getSaldoVisto(), formulario.getConteo(),
						formulario.getMotivo(), usuario.getId());
				redireccion.addFlashAttribute("exito", "Saldo de %s actualizado a %d."
						.formatted(ubicacion.getTitulo().toLowerCase(), formulario.getConteo()));
				return "redirect:/productos/{id}/movimientos";
			}
			catch (ReglaNegocioException ex) {
				errores.reject("regla", ex.getMessage());
			}
		}
		Existencia existencia = inventario.obtenerParaAjuste(id, ubicacion);
		formulario.setSaldoVisto(existencia.saldo(ubicacion));
		return mostrarAjuste(existencia, ubicacion, model);
	}

	@GetMapping("/{id}/movimientos")
	String movimientos(@PathVariable long id, @RequestParam(defaultValue = "0") int pagina, Model model) {
		model.addAttribute("existencia", inventario.obtener(id));
		model.addAttribute("movimientos", inventario.movimientos(id, pagina(pagina)));
		model.addAttribute("zona", ZoneId.systemDefault());
		return "productos/movimientos";
	}

	private static String mostrarAjuste(Existencia existencia, Ubicacion ubicacion, Model model) {
		model.addAttribute("existencia", existencia);
		model.addAttribute("ubicacion", ubicacion);
		model.addAttribute("ubicaciones", Ubicacion.values());
		return "productos/ajuste";
	}

	private static PageRequest pagina(int numero) {
		return PageRequest.of(Math.clamp(numero, 0, 100_000), POR_PAGINA);
	}
}
