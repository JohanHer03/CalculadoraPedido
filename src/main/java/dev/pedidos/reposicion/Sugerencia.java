package dev.pedidos.reposicion;

import java.math.BigDecimal;
import java.util.List;

import dev.pedidos.calculo.Parametros;
import dev.pedidos.inventario.Existencia;

/**
 * Pedido calculado con las ventas y saldos del sistema.
 *
 * @param hayHistorial si es falso, todavía no pasa un día completo desde la primera venta y no hay base para sugerir
 * @param ultimoPedido número del último pedido que se tomó en cuenta, o 0 si no hay ninguno
 */
public record Sugerencia(Parametros parametros, boolean hayHistorial, long ultimoPedido, List<Linea> lineas) {

	public List<Linea> porPedir() {
		return lineas.stream().filter(linea -> linea.cantidad() > 0).toList();
	}

	public List<Linea> suficientes() {
		return lineas.stream().filter(linea -> linea.cantidad() == 0).toList();
	}

	/** @param enCamino unidades ya pedidas que no han llegado */
	public record Linea(Existencia existencia, BigDecimal ventaDiaria, long enCamino, long cantidad) {
	}
}
