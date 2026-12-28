package dev.pedidos.inventario;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import dev.pedidos.ReglaNegocioException;
import dev.pedidos.usuarios.Usuario;
import dev.pedidos.usuarios.UsuarioRepository;

@Service
@Transactional
public class InventarioService {

	private final ProductoRepository productos;
	private final ExistenciaRepository existencias;
	private final MovimientoRepository movimientos;
	private final UsuarioRepository usuarios;

	InventarioService(ProductoRepository productos, ExistenciaRepository existencias,
			MovimientoRepository movimientos, UsuarioRepository usuarios) {
		this.productos = productos;
		this.existencias = existencias;
		this.movimientos = movimientos;
		this.usuarios = usuarios;
	}

	@Transactional(readOnly = true)
	public Page<Existencia> buscar(String texto, boolean conInactivos, Pageable pagina) {
		return existencias.buscar(texto.strip(), conInactivos, pagina);
	}

	@Transactional(readOnly = true)
	public Existencia obtener(long idProducto) {
		return existencias.conProducto(idProducto).orElseThrow(InventarioService::productoInexistente);
	}

	@Transactional(readOnly = true)
	public List<Existencia> obtenerTodos(Set<Long> idsProductos) {
		return exigirTodos(existencias.conProductos(idsProductos), idsProductos);
	}

	@Transactional(readOnly = true)
	public List<Existencia> activos() {
		return existencias.activas();
	}

	@Transactional(readOnly = true)
	public Page<Existencia> disponiblesParaTraspaso(String texto, Pageable pagina) {
		return existencias.conBodega(texto.strip(), pagina);
	}

	/**
	 * Pasa unidades de bodega a tienda, todo o nada. Las cantidades nulas o en cero se ignoran.
	 *
	 * @param bodegaVista saldo de bodega que veía quien hizo el traspaso. Si ya cambió se rechaza, para que un
	 *                    envío repetido no pase las unidades dos veces.
	 * @return unidades traspasadas
	 */
	public int traspasarATienda(Map<Long, Integer> cantidades, Map<Long, Integer> bodegaVista, long idUsuario) {
		Map<Long, Integer> pedidas = cantidades.entrySet().stream()
				.filter(pedida -> pedida.getValue() != null && pedida.getValue() > 0)
				.collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
		if (pedidas.isEmpty()) {
			throw new ReglaNegocioException("Escribe cuántas unidades pasar de al menos un producto.");
		}
		List<Existencia> bloqueadas = bloquearTodos(pedidas.keySet());
		String problemas = bloqueadas.stream()
				.map(existencia -> problemaDeTraspaso(existencia, pedidas.get(existencia.getProducto().getId()),
						bodegaVista.get(existencia.getProducto().getId())))
				.filter(Objects::nonNull)
				.collect(Collectors.joining(" "));
		if (!problemas.isEmpty()) {
			throw new ReglaNegocioException("No se pasó nada. " + problemas);
		}
		Usuario usuario = usuarios.getReferenceById(idUsuario);
		for (Existencia existencia : bloqueadas) {
			int cantidad = pedidas.get(existencia.getProducto().getId());
			cambiarSaldo(existencia, Ubicacion.BODEGA, -cantidad, TipoMovimiento.TRASPASO, "De bodega a tienda", usuario);
			cambiarSaldo(existencia, Ubicacion.TIENDA, cantidad, TipoMovimiento.TRASPASO, "De bodega a tienda", usuario);
		}
		return pedidas.values().stream().mapToInt(Integer::intValue).sum();
	}

	private static String problemaDeTraspaso(Existencia existencia, int cantidad, Integer vista) {
		String nombre = existencia.getProducto().getNombre();
		if (vista == null || vista != existencia.getBodega()) {
			return "%s: el saldo de bodega cambió y ahora es %d.".formatted(nombre, existencia.getBodega());
		}
		if (cantidad > existencia.getBodega()) {
			return "%s: solo hay %d en bodega.".formatted(nombre, existencia.getBodega());
		}
		return null;
	}

	/** Suma a bodega lo que llegó de un pedido. La existencia debe venir de {@link #bloquearTodos}. */
	@Transactional(propagation = Propagation.MANDATORY)
	public void sumarRecepcion(Existencia existencia, int cantidad, long idPedido, long idUsuario) {
		cambiarSaldo(existencia, Ubicacion.BODEGA, cantidad, TipoMovimiento.RECEPCION, "Pedido " + idPedido,
				usuarios.getReferenceById(idUsuario));
	}

	/** Bloquea los saldos hasta que termine la transacción de quien llama. */
	@Transactional(propagation = Propagation.MANDATORY)
	public List<Existencia> bloquearTodos(Set<Long> idsProductos) {
		List<Existencia> bloqueadas = exigirTodos(existencias.bloquearTodas(idsProductos), idsProductos);
		// Trae los productos en una sola consulta, en vez de una por cada línea.
		productos.findAllById(idsProductos);
		return bloqueadas;
	}

	/** Descuenta de tienda lo vendido. La existencia debe venir de {@link #bloquearTodos}. */
	@Transactional(propagation = Propagation.MANDATORY)
	public void descontarVenta(Existencia existencia, int cantidad, long idVenta, long idUsuario) {
		cambiarSaldo(existencia, Ubicacion.TIENDA, -cantidad, TipoMovimiento.VENTA, "Venta " + idVenta,
				usuarios.getReferenceById(idUsuario));
	}

	/** Devuelve a tienda lo de una venta cancelada. La existencia debe venir de {@link #bloquearTodos}. */
	@Transactional(propagation = Propagation.MANDATORY)
	public void devolverVenta(Existencia existencia, int cantidad, long idVenta, long idUsuario) {
		cambiarSaldo(existencia, Ubicacion.TIENDA, cantidad, TipoMovimiento.CANCELACION, "Venta " + idVenta,
				usuarios.getReferenceById(idUsuario));
	}

	@PuedeCambiarSaldo
	@Transactional(readOnly = true)
	public Existencia obtenerParaAjuste(long idProducto, Ubicacion ubicacion) {
		return obtener(idProducto);
	}

	@Transactional(readOnly = true)
	public Page<Movimiento> movimientos(long idProducto, Pageable pagina) {
		return movimientos.deProducto(idProducto, pagina);
	}

	public Producto crear(String codigo, String nombre, BigDecimal precio) {
		String normalizado = normalizarCodigo(codigo);
		try {
			Producto producto = productos.saveAndFlush(new Producto(normalizado, nombre.strip(), precio));
			existencias.save(new Existencia(producto));
			return producto;
		}
		catch (DataIntegrityViolationException ex) {
			throw new ReglaNegocioException("El código «%s» ya existe.".formatted(normalizado));
		}
	}

	public void editar(long idProducto, String nombre, BigDecimal precio, boolean activo) {
		Existencia existencia = bloquear(idProducto);
		Producto producto = existencia.getProducto();
		if (producto.isActivo() && !activo && existencia.getTotal() > 0) {
			throw new ReglaNegocioException(
					"Todavía hay %d unidades. Deja sus saldos en cero antes de desactivarlo.".formatted(existencia.getTotal()));
		}
		producto.actualizar(nombre.strip(), precio);
		producto.cambiarActivo(activo);
	}

	/**
	 * Fija el saldo según un conteo físico.
	 *
	 * @param saldoVisto saldo que veía quien contó. Si ya cambió, el conteo no es confiable y se rechaza, en vez de
	 *                   borrar en silencio lo que otra persona acaba de registrar.
	 */
	@PuedeCambiarSaldo
	public void ajustar(long idProducto, Ubicacion ubicacion, int saldoVisto, int conteo, String motivo, long idUsuario) {
		if (conteo < 0) {
			throw new ReglaNegocioException("El conteo no puede ser negativo.");
		}
		Existencia existencia = bloquear(idProducto);
		int saldo = existencia.saldo(ubicacion);
		if (saldo != saldoVisto) {
			throw new ReglaNegocioException(
					"El saldo cambió de %d a %d mientras contabas. Revisa el conteo y guarda otra vez.".formatted(saldoVisto, saldo));
		}
		if (conteo == saldo) {
			throw new ReglaNegocioException("El conteo coincide con el saldo: no hay nada que ajustar.");
		}
		cambiarSaldo(existencia, ubicacion, conteo - saldo, TipoMovimiento.AJUSTE, motivo.strip(),
				usuarios.getReferenceById(idUsuario));
	}

	/**
	 * Crea los productos nuevos con sus saldos. De los que ya existen solo actualiza nombre y precio: sus saldos
	 * reflejan la operación diaria y un archivo viejo no debe pisarlos.
	 */
	public ResultadoImportacion importar(List<ProductoCatalogo> catalogo, long idUsuario) {
		Usuario usuario = usuarios.getReferenceById(idUsuario);
		Map<String, Producto> existentes = productos
				.findByCodigoIn(catalogo.stream().map(fila -> normalizarCodigo(fila.codigo())).toList()).stream()
				.collect(Collectors.toMap(Producto::getCodigo, Function.identity()));
		for (ProductoCatalogo fila : catalogo) {
			String codigo = normalizarCodigo(fila.codigo());
			Producto existente = existentes.get(codigo);
			if (existente != null) {
				existente.actualizar(fila.nombre(), fila.precio());
				continue;
			}
			Existencia existencia = existencias.save(
					new Existencia(productos.save(new Producto(codigo, fila.nombre(), fila.precio()))));
			cargarSaldoInicial(existencia, Ubicacion.TIENDA, fila.tienda(), usuario);
			cargarSaldoInicial(existencia, Ubicacion.BODEGA, fila.bodega(), usuario);
		}
		return new ResultadoImportacion(catalogo.size() - existentes.size(), existentes.size());
	}

	private void cargarSaldoInicial(Existencia existencia, Ubicacion ubicacion, int cantidad, Usuario usuario) {
		if (cantidad > 0) {
			cambiarSaldo(existencia, ubicacion, cantidad, TipoMovimiento.CARGA_INICIAL, "Importación de catálogo", usuario);
		}
	}

	/** Único lugar donde cambia un saldo, para que ningún cambio quede sin movimiento. */
	private void cambiarSaldo(Existencia existencia, Ubicacion ubicacion, int cantidad, TipoMovimiento tipo,
			String motivo, Usuario usuario) {
		if (cantidad > 0 && !existencia.getProducto().isActivo()) {
			// Un producto inactivo no aparece en las pantallas del día: sus unidades quedarían olvidadas.
			throw new ReglaNegocioException("%s está desactivado. Un administrador debe activarlo antes de sumarle unidades."
					.formatted(existencia.getProducto().getNombre()));
		}
		int saldo = Math.addExact(existencia.saldo(ubicacion), cantidad);
		existencia.fijarSaldo(ubicacion, saldo);
		movimientos.save(new Movimiento(existencia.getProducto(), usuario, ubicacion, tipo, cantidad, saldo, motivo));
	}

	private Existencia bloquear(long idProducto) {
		return existencias.bloquear(idProducto).orElseThrow(InventarioService::productoInexistente);
	}

	private static List<Existencia> exigirTodos(List<Existencia> encontradas, Set<Long> idsProductos) {
		if (encontradas.size() != idsProductos.size()) {
			throw productoInexistente();
		}
		return encontradas;
	}

	private static String normalizarCodigo(String codigo) {
		return codigo.strip().toUpperCase(Locale.ROOT);
	}

	private static ReglaNegocioException productoInexistente() {
		return new ReglaNegocioException("Ese producto ya no existe.");
	}
}
