package dev.pedidos.web;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class FormularioProducto {

	@NotBlank(message = "Escribe un código.")
	@Size(max = 40, message = "Usa hasta 40 caracteres.")
	private String codigo;
	@NotBlank(message = "Escribe un nombre.")
	@Size(max = 120, message = "Usa hasta 120 caracteres.")
	private String nombre;
	@NotNull(message = "Escribe un precio.")
	@DecimalMin(value = "0", message = "El precio no puede ser negativo.")
	@DecimalMax(value = "999999999", message = "El precio es demasiado grande.")
	@Digits(integer = 9, fraction = 2, message = "Usa hasta 2 decimales.")
	private BigDecimal precio;
	private boolean activo = true;

	public String getCodigo() {
		return codigo;
	}

	public void setCodigo(String codigo) {
		this.codigo = codigo;
	}

	public String getNombre() {
		return nombre;
	}

	public void setNombre(String nombre) {
		this.nombre = nombre;
	}

	public BigDecimal getPrecio() {
		return precio;
	}

	public void setPrecio(BigDecimal precio) {
		this.precio = precio;
	}

	public boolean isActivo() {
		return activo;
	}

	public void setActivo(boolean activo) {
		this.activo = activo;
	}
}
