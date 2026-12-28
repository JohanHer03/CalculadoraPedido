package dev.pedidos.ventas;

import org.springframework.data.domain.Page;

/**
 * @param ventas incluye las canceladas, para que quede a la vista qué pasó
 * @param cobrado lo vendido en todo el día, no solo en la página
 */
public record VentasDelDia(Page<ResumenVenta> ventas, TotalVentas cobrado) {
}
