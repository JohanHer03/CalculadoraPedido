package dev.pedidos.reposicion;

import java.time.Instant;

/** @param recibidoEn nulo mientras el pedido viene en camino */
public record ResumenPedido(long id, Instant creadoEn, String enviadoPor, long productos, long unidades, Instant recibidoEn) {
}
