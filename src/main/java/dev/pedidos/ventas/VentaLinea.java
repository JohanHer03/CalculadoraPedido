package dev.pedidos.ventas;

import java.math.BigDecimal;

import dev.pedidos.inventario.Producto;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

@Entity
public class VentaLinea {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Venta venta;
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Producto producto;
	private int cantidad;
	private BigDecimal precio;

	protected VentaLinea() {
	}

	VentaLinea(Venta venta, Producto producto, int cantidad, BigDecimal precio) {
		this.venta = venta;
		this.producto = producto;
		this.cantidad = cantidad;
		this.precio = precio;
	}

	public Producto getProducto() {
		return producto;
	}

	public int getCantidad() {
		return cantidad;
	}

	public BigDecimal getPrecio() {
		return precio;
	}

	public BigDecimal getSubtotal() {
		return precio.multiply(BigDecimal.valueOf(cantidad));
	}
}
