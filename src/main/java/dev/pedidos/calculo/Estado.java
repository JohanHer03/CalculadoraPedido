package dev.pedidos.calculo;

public enum Estado {
	/** Se vende y ya no queda nada. */
	AGOTADO,
	/** Queda stock, pero no alcanza para los días objetivo. */
	PEDIR,
	/** El stock alcanza para los días objetivo. */
	SUFICIENTE,
	/** No tuvo ventas en el periodo, así que no hay base para sugerir un pedido. */
	SIN_VENTAS
}
