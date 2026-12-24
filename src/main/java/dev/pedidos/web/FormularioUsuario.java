package dev.pedidos.web;

import dev.pedidos.usuarios.Rol;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Sirve para crear y editar; al editar, el usuario no cambia y la clave va en su propio formulario. */
public class FormularioUsuario {

	private String usuario = "";
	@NotBlank(message = "Escribe un nombre.")
	@Size(max = 80, message = "Usa hasta 80 caracteres.")
	private String nombre;
	private String clave = "";
	@NotNull(message = "Elige un rol.")
	private Rol rol;
	private boolean activo = true;

	public String getUsuario() {
		return usuario;
	}

	public void setUsuario(String usuario) {
		this.usuario = usuario;
	}

	public String getNombre() {
		return nombre;
	}

	public void setNombre(String nombre) {
		this.nombre = nombre;
	}

	public String getClave() {
		return clave;
	}

	public void setClave(String clave) {
		this.clave = clave;
	}

	public Rol getRol() {
		return rol;
	}

	public void setRol(Rol rol) {
		this.rol = rol;
	}

	public boolean isActivo() {
		return activo;
	}

	public void setActivo(boolean activo) {
		this.activo = activo;
	}
}
