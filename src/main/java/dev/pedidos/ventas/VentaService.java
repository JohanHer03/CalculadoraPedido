package dev.pedidos.ventas;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.pedidos.ReglaNegocioException;
import dev.pedidos.inventario.InventarioService;
import dev.pedidos.usuarios.UsuarioRepository;

@Service
@Transactional
public class VentaService {

	private final VentaRepository ventas;
	private final InventarioService inventario;
	private final UsuarioRepository usuarios;

	VentaService(VentaRepository ventas, InventarioService inventario, UsuarioRepository usuarios) {
		this.ventas = ventas;
		this.inventario = inventario;
		this.usuarios = usuarios;
	}

	@Transactional(readOnly = true)
	public Cotizacion cotizar(Map<Long, Integer> cantidades) {
		return Cotizacion.de(inventario.obtenerTodos(cantidades.keySet()), cantidades);
	}

	/**
	 * Registra la venta y descuenta de tienda, todo o nada.
	 *
	 * @param clave      identifica el intento: si ya se cobró, devuelve esa misma venta en vez de crear otra
	 * @param totalVisto total que vio el vendedor. Si un precio cambió, se rechaza para que no cobre una cantidad
	 *                   distinta de la que dijo al cliente.
	 * @return número de la venta
	 */
	public long cobrar(UUID clave, Map<Long, Integer> cantidades, BigDecimal totalVisto, long idUsuario) {
		if (cantidades.isEmpty()) {
			throw new ReglaNegocioException("Agrega al menos un producto.");
		}
		Cotizacion cotizacion = Cotizacion.de(inventario.bloquearTodos(cantidades.keySet()), cantidades);
		// Se busca ya con los productos bloqueados: un doble clic espera aquí a que termine el primero y lo encuentra.
		Optional<Long> yaCobrada = cobradaCon(clave, idUsuario);
		if (yaCobrada.isPresent()) {
			return yaCobrada.get();
		}
		rechazarSiHayProblemas(cotizacion.lineas());
		if (cotizacion.total().compareTo(totalVisto) != 0) {
			throw new ReglaNegocioException("El total cambió de %s a %s. Revísalo y cobra otra vez."
					.formatted(dinero(totalVisto), dinero(cotizacion.total())));
		}

		Venta venta = new Venta(clave, usuarios.getReferenceById(idUsuario), cotizacion.total());
		cotizacion.lineas().forEach(linea -> venta.agregar(linea.existencia().getProducto(), linea.cantidad(),
				linea.existencia().getProducto().getPrecio()));
		ventas.save(venta);
		cotizacion.lineas().forEach(linea -> inventario.descontarVenta(linea.existencia(), linea.cantidad(),
				venta.getId(), idUsuario));
		return venta.getId();
	}

	@Transactional(readOnly = true)
	public Optional<Long> cobradaCon(UUID clave, long idUsuario) {
		return ventas.idPorClave(clave, idUsuario);
	}

	/** @param deTodos si es falso, solo encuentra las ventas de ese usuario */
	@Transactional(readOnly = true)
	public Venta obtener(long id, boolean deTodos, long idUsuario) {
		return ventas.conLineas(id, deTodos, idUsuario)
				.orElseThrow(() -> new ReglaNegocioException("Esa venta no existe."));
	}

	/** @param deTodos si es falso, solo incluye las ventas de ese usuario */
	@Transactional(readOnly = true)
	public VentasDelDia delDia(LocalDate dia, boolean deTodos, long idUsuario, Pageable pagina) {
		Instant desde = dia.atStartOfDay(ZoneId.systemDefault()).toInstant();
		Instant hasta = dia.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant();
		return new VentasDelDia(ventas.entre(desde, hasta, deTodos, idUsuario, pagina),
				ventas.totalEntre(desde, hasta, deTodos, idUsuario).orElse(BigDecimal.ZERO));
	}

	private static void rechazarSiHayProblemas(List<Cotizacion.Linea> lineas) {
		String problemas = lineas.stream().filter(linea -> linea.problema() != null)
				.map(linea -> "%s: %s".formatted(linea.existencia().getProducto().getNombre(), linea.problema()))
				.collect(Collectors.joining(" "));
		if (!problemas.isEmpty()) {
			throw new ReglaNegocioException("No se cobró. " + problemas);
		}
	}

	private static String dinero(BigDecimal cantidad) {
		return String.format(Locale.US, "$%,.2f", cantidad);
	}
}
