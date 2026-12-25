package dev.pedidos.ventas;

import java.math.BigDecimal;

import org.springframework.data.domain.Page;

/** @param total lo vendido en todo el día, no solo en la página */
public record VentasDelDia(Page<ResumenVenta> ventas, BigDecimal total) {
}
