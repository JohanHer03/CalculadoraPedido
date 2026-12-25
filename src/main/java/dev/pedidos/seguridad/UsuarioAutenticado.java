package dev.pedidos.seguridad;

import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.userdetails.User;

import dev.pedidos.usuarios.Rol;
import dev.pedidos.usuarios.Usuario;

/** Identidad de la sesión. Hereda la igualdad por nombre de usuario, que es la que usa el registro de sesiones. */
public class UsuarioAutenticado extends User {

	private final long id;
	private final String nombre;
	private final boolean admin;

	public UsuarioAutenticado(Usuario usuario) {
		super(usuario.getUsuario(), usuario.getClaveHash(), usuario.isActivo(), true, true, true,
				AuthorityUtils.createAuthorityList("ROLE_" + usuario.getRol().name()));
		this.id = usuario.getId();
		this.nombre = usuario.getNombre();
		this.admin = usuario.getRol() == Rol.ADMIN;
	}

	public long getId() {
		return id;
	}

	public boolean esAdmin() {
		return admin;
	}

	public String getNombre() {
		return nombre;
	}
}
