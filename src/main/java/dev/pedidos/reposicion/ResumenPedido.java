package dev.pedidos.reposicion;

import java.time.Instant;

/** @param recibidoEn y {@code canceladoEn} son nulos mientras el pedido viene en camino */
public record ResumenPedido(long id, Instant creadoEn, String enviadoPor, long productos, long unidades,
		Instant recibidoEn, Instant canceladoEn) {

	public boolean enCamino() {
		return recibidoEn == null && canceladoEn == null;
	}
}
