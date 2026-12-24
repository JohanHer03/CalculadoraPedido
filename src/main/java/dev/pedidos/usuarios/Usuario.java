package dev.pedidos.usuarios;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class Usuario {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private String usuario;
	private String nombre;
	private String claveHash;
	@Enumerated(EnumType.STRING)
	private Rol rol;
	private boolean activo = true;

	protected Usuario() {
	}

	Usuario(String usuario, String nombre, String claveHash, Rol rol) {
		this.usuario = usuario;
		this.nombre = nombre;
		this.claveHash = claveHash;
		this.rol = rol;
	}

	void actualizar(String nombre, Rol rol, boolean activo) {
		this.nombre = nombre;
		this.rol = rol;
		this.activo = activo;
	}

	void cambiarClave(String claveHash) {
		this.claveHash = claveHash;
	}

	public Long getId() {
		return id;
	}

	public String getUsuario() {
		return usuario;
	}

	public String getNombre() {
		return nombre;
	}

	public String getClaveHash() {
		return claveHash;
	}

	public Rol getRol() {
		return rol;
	}

	public boolean isActivo() {
		return activo;
	}
}
