package dev.pedidos.inventario;

import java.math.BigDecimal;

/** Producto leído de un archivo de catálogo, con sus saldos iniciales. */
public record ProductoCatalogo(String codigo, String nombre, BigDecimal precio, int tienda, int bodega) {
}
