package dev.pedidos.ventas;

import java.math.BigDecimal;
import java.time.Instant;

public record ResumenVenta(long id, Instant creadoEn, String vendedor, long unidades, BigDecimal total, boolean cancelada) {
}
