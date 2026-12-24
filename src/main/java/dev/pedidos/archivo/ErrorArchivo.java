package dev.pedidos.archivo;

/** Problema en una fila, numerada como la ve el usuario en su hoja de cálculo (la primera es la 1). */
public record ErrorArchivo(int fila, String mensaje) {
}
