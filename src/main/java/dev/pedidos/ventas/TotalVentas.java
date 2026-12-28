package dev.pedidos.ventas;

import java.math.BigDecimal;

/** Lo vendido en un periodo, sin las ventas canceladas. */
public record TotalVentas(long ventas, BigDecimal total) {
}
