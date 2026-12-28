package dev.pedidos.reposicion;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.pedidos.Motivo;
import dev.pedidos.ReglaNegocioException;
import dev.pedidos.calculo.CalculadoraPedido;
import dev.pedidos.calculo.LineaPedido;
import dev.pedidos.calculo.Parametros;
import dev.pedidos.calculo.Producto;
import dev.pedidos.inventario.Existencia;
import dev.pedidos.inventario.InventarioService;
import dev.pedidos.usuarios.UsuarioRepository;
import dev.pedidos.ventas.HistorialVentas;
import dev.pedidos.ventas.VentaService;

@Service
@Transactional
public class PedidoService {

	private static final int MAX_DIAS_VENTA = 30;

	private final PedidoRepository pedidos;
	private final CicloService ciclo;
	private final InventarioService inventario;
	private final VentaService ventas;
	private final CalculadoraPedido calculadora;
	private final UsuarioRepository usuarios;

	PedidoService(PedidoRepository pedidos, CicloService ciclo, InventarioService inventario, VentaService ventas,
			CalculadoraPedido calculadora, UsuarioRepository usuarios) {
		this.pedidos = pedidos;
		this.ciclo = ciclo;
		this.inventario = inventario;
		this.ventas = ventas;
		this.calculadora = calculadora;
		this.usuarios = usuarios;
	}

	/** Cuenta como disponible lo que hay en tienda, en bodega y en camino, para no pedir dos veces lo mismo. */
	@Transactional(readOnly = true)
	public Sugerencia sugerir() {
		// Antes que lo demás: si entra otro pedido mientras se calcula, el envío lo detecta.
		long ultimo = pedidos.ultimo();
		HistorialVentas historial = ventas.historial(LocalDate.now(), MAX_DIAS_VENTA);
		Map<Long, Long> enCamino = pedidos.enCamino().stream()
				.collect(Collectors.toMap(UnidadesProducto::idProducto, UnidadesProducto::unidades));
		Parametros parametros = ciclo.vigente().conVentasDe(Math.max(historial.dias(), 1));

		List<Existencia> existencias = inventario.activos();
		List<LineaPedido> calculadas = calculadora.calcular(existencias.stream()
				.map(existencia -> new Producto(existencia.getProducto().getCodigo(), existencia.getProducto().getNombre(),
						BigDecimal.valueOf(historial.unidades(existencia.getProducto().getId())),
						BigDecimal.valueOf(existencia.getTotal() + enCamino.getOrDefault(existencia.getProducto().getId(), 0L))))
				.toList(), parametros).lineas();

		List<Sugerencia.Linea> lineas = new ArrayList<>();
		for (int i = 0; i < existencias.size(); i++) {
			Existencia existencia = existencias.get(i);
			lineas.add(new Sugerencia.Linea(existencia, calculadas.get(i).ventaDiaria(),
					enCamino.getOrDefault(existencia.getProducto().getId(), 0L), calculadas.get(i).cantidad()));
		}
		return new Sugerencia(parametros, historial.dias() > 0, ultimo, lineas);
	}

	/**
	 * Envía el pedido. Las cantidades nulas o en cero no se piden.
	 *
	 * @param clave       identifica el intento: si ya se envió, devuelve ese mismo pedido en vez de crear otro
	 * @param ultimoVisto último pedido que la sugerencia tomó en cuenta. Si ya hay otro, las cantidades podrían
	 *                    repetir lo que alguien más acaba de pedir, así que se rechaza.
	 * @return número del pedido
	 */
	public long enviar(UUID clave, long ultimoVisto, Map<Long, Integer> cantidades, long idUsuario) {
		pedidos.bloquearEnvios();
		Optional<Long> yaEnviado = pedidos.idPorClave(clave, idUsuario);
		if (yaEnviado.isPresent()) {
			return yaEnviado.get();
		}
		Map<Long, Integer> pedidas = cantidades.entrySet().stream()
				.filter(pedida -> pedida.getValue() != null && pedida.getValue() > 0)
				.collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
		if (pedidas.isEmpty()) {
			throw new ReglaNegocioException("Escribe cuánto pedir de al menos un producto.");
		}
		long ultimo = pedidos.ultimo();
		if (ultimo != ultimoVisto) {
			throw new ReglaNegocioException(
					"Alguien envió el pedido %d mientras preparabas este. Ya está sumado en «En camino»: revisa tus cantidades."
							.formatted(ultimo));
		}
		PedidoEnviado pedido = new PedidoEnviado(clave, usuarios.getReferenceById(idUsuario));
		for (Existencia existencia : inventario.obtenerTodos(pedidas.keySet())) {
			if (!existencia.getProducto().isActivo()) {
				throw new ReglaNegocioException("%s ya no está a la venta.".formatted(existencia.getProducto().getNombre()));
			}
			pedido.agregar(existencia.getProducto(), pedidas.get(existencia.getProducto().getId()));
		}
		return pedidos.save(pedido).getId();
	}

	/**
	 * Suma a bodega lo que llegó y cierra el pedido. Lo que faltó deja de estar en camino y vuelve a sugerirse.
	 *
	 * @param recibidas unidades que llegaron de cada producto del pedido; cero si no llegó
	 */
	public void recibir(long idPedido, Map<Long, Integer> recibidas, long idUsuario) {
		PedidoEnviado pedido = bloquearEnCamino(idPedido);
		Map<Long, PedidoLinea> lineas = pedido.getLineas().stream()
				.collect(Collectors.toMap(linea -> linea.getProducto().getId(), Function.identity()));
		if (!lineas.keySet().equals(recibidas.keySet()) || recibidas.values().stream().anyMatch(Objects::isNull)) {
			throw new ReglaNegocioException("Escribe cuánto llegó de cada producto. Si no llegó, escribe 0.");
		}
		for (Existencia existencia : inventario.bloquearTodos(lineas.keySet())) {
			long idProducto = existencia.getProducto().getId();
			int unidades = recibidas.get(idProducto);
			lineas.get(idProducto).recibir(unidades);
			if (unidades > 0) {
				inventario.sumarRecepcion(existencia, unidades, idPedido, idUsuario);
			}
		}
		pedido.recibir(usuarios.getReferenceById(idUsuario));
	}

	/**
	 * Cierra un pedido que no va a llegar. Sus unidades dejan de estar en camino y vuelven a sugerirse.
	 *
	 * @param deTodos si es falso, solo puede cancelarlo quien lo envió
	 */
	public void cancelar(long idPedido, String motivo, boolean deTodos, long idUsuario) {
		String explicacion = Motivo.exigir(motivo);
		PedidoEnviado pedido = bloquearEnCamino(idPedido);
		if (!deTodos && pedido.getUsuario().getId() != idUsuario) {
			throw new ReglaNegocioException("Solo puede cancelarlo quien lo envió o un administrador.");
		}
		pedido.cancelar(usuarios.getReferenceById(idUsuario), explicacion);
	}

	private PedidoEnviado bloquearEnCamino(long idPedido) {
		PedidoEnviado pedido = pedidos.bloquear(idPedido).orElseThrow(PedidoService::pedidoInexistente);
		if (!pedido.isEnCamino()) {
			throw new ReglaNegocioException(pedido.avisoDeCierre());
		}
		return pedido;
	}

	@Transactional(readOnly = true)
	public PedidoEnviado obtener(long id) {
		return pedidos.conLineas(id).orElseThrow(PedidoService::pedidoInexistente);
	}

	@Transactional(readOnly = true)
	public Page<ResumenPedido> listar(Pageable pagina) {
		return pedidos.resumenes(pagina);
	}

	@Transactional(readOnly = true)
	public List<ResumenPedido> enCamino() {
		return pedidos.resumenesEnCamino();
	}

	private static ReglaNegocioException pedidoInexistente() {
		return new ReglaNegocioException("Ese pedido no existe.");
	}
}
