package dev.pedidos.seguridad;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import dev.pedidos.usuarios.UsuarioRepository;
import dev.pedidos.usuarios.UsuarioService;

@Service
class UsuarioAutenticadoService implements UserDetailsService {

	private final UsuarioRepository usuarios;

	UsuarioAutenticadoService(UsuarioRepository usuarios) {
		this.usuarios = usuarios;
	}

	@Override
	public UserDetails loadUserByUsername(String usuario) {
		return usuarios.findByUsuario(UsuarioService.normalizar(usuario))
				.map(UsuarioAutenticado::new)
				.orElseThrow(() -> new UsernameNotFoundException("Usuario desconocido"));
	}
}
