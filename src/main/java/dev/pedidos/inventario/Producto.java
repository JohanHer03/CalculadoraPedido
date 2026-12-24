package dev.pedidos.inventario;

import java.math.BigDecimal;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/** Producto del catálogo. Sus saldos viven en {@link Existencia}, para que editarlo nunca los pise. */
@Entity
public class Producto {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private String codigo;
	private String nombre;
	private BigDecimal precio;
	private boolean activo = true;

	protected Producto() {
	}

	Producto(String codigo, String nombre, BigDecimal precio) {
		this.codigo = codigo;
		this.nombre = nombre;
		this.precio = precio;
	}

	void actualizar(String nombre, BigDecimal precio) {
		this.nombre = nombre;
		this.precio = precio;
	}

	void cambiarActivo(boolean activo) {
		this.activo = activo;
	}

	public Long getId() {
		return id;
	}

	public String getCodigo() {
		return codigo;
	}

	public String getNombre() {
		return nombre;
	}

	public BigDecimal getPrecio() {
		return precio;
	}

	public boolean isActivo() {
		return activo;
	}
}
