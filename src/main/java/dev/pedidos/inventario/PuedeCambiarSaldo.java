package dev.pedidos.inventario;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.security.access.prepost.PreAuthorize;

/** Bodega solo ajusta su propio saldo; el de tienda lo ajusta un administrador. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("hasRole('ADMIN') or (hasRole('BODEGA') and #ubicacion.name() == 'BODEGA')")
@interface PuedeCambiarSaldo {
}
