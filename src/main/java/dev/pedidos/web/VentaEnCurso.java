package dev.pedidos.web;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.SessionScope;

import dev.pedidos.ReglaNegocioException;

/** Productos que el vendedor lleva reunidos, antes de cobrar. No aparta unidades: el saldo se revisa al cobrar. */
@Component
@SessionScope
public class VentaEnCurso {

	static final int MAX_CANTIDAD = 9_999;
	private static final int MAX_PRODUCTOS = 100;

	private final Map<Long, Integer> cantidades = new LinkedHashMap<>();
	private UUID clave = UUID.randomUUID();

	public synchronized UUID clave() {
		return clave;
	}

	public synchronized Map<Long, Integer> cantidades() {
		return new LinkedHashMap<>(cantidades);
	}

	public synchronized void agregar(long idProducto) {
		if (!cantidades.containsKey(idProducto) && cantidades.size() == MAX_PRODUCTOS) {
			throw new ReglaNegocioException("Una venta lleva hasta %d productos distintos.".formatted(MAX_PRODUCTOS));
		}
		cantidades.merge(idProducto, 1, (actual, una) -> Math.min(actual + una, MAX_CANTIDAD));
	}

	/** Cambia solo los productos que siguen en la venta: otra pestaña pudo haber quitado alguno. */
	public synchronized void cambiar(Map<Long, Integer> nuevas) {
		nuevas.forEach((idProducto, cantidad) -> cantidades.computeIfPresent(idProducto, (id, anterior) -> cantidad));
	}

	public synchronized void quitar(long idProducto) {
		cantidades.remove(idProducto);
	}

	/** Empieza otra venta, salvo que ya haya empezado una distinta de la que se cobró. */
	public synchronized void terminar(UUID claveCobrada) {
		if (clave.equals(claveCobrada)) {
			cantidades.clear();
			clave = UUID.randomUUID();
		}
	}
}
