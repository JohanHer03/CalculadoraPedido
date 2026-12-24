package dev.pedidos.calculo;

import java.math.BigDecimal;

/**
 * @param ventaDiaria    promedio de unidades por día, redondeado a 2 decimales
 * @param diasInventario días que dura el stock actual, redondeado a 1 decimal; nulo si no hubo ventas
 * @param cantidad       unidades completas que hay que pedir
 */
public record LineaPedido(
		String codigo,
		String producto,
		BigDecimal ventaDiaria,
		BigDecimal stock,
		BigDecimal diasInventario,
		long cantidad,
		Estado estado) {
}
