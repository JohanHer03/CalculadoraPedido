package dev.pedidos.usuarios;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.pedidos.ReglaNegocioException;

@Service
@Transactional
public class UsuarioService {

	private static final int CLAVE_MINIMA = 10;
	/** BCrypt no toma en cuenta lo que pase de 72 bytes. */
	private static final int CLAVE_MAXIMA_BYTES = 72;
	private static final Pattern NOMBRE_DE_USUARIO = Pattern.compile("[a-z0-9._-]{3,40}");

	private final UsuarioRepository usuarios;
	private final PasswordEncoder codificador;

	UsuarioService(UsuarioRepository usuarios, PasswordEncoder codificador) {
		this.usuarios = usuarios;
		this.codificador = codificador;
	}

	public static String normalizar(String usuario) {
		return usuario.strip().toLowerCase(Locale.ROOT);
	}

	@Transactional(readOnly = true)
	public List<Usuario> listar() {
		return usuarios.findAllByOrderByActivoDescNombreAsc();
	}

	@Transactional(readOnly = true)
	public Usuario obtener(long id) {
		return usuarios.findById(id).orElseThrow(() -> new ReglaNegocioException("Ese usuario ya no existe."));
	}

	public Usuario crear(String usuario, String nombre, String clave, Rol rol) {
		String normalizado = normalizar(usuario);
		if (!NOMBRE_DE_USUARIO.matcher(normalizado).matches()) {
			throw new ReglaNegocioException("El usuario lleva de 3 a 40 letras sin acento, números, puntos o guiones.");
		}
		validarClave(clave);
		try {
			return usuarios.saveAndFlush(new Usuario(normalizado, nombre.strip(), codificador.encode(clave), rol));
		}
		catch (DataIntegrityViolationException ex) {
			throw new ReglaNegocioException("El usuario «%s» ya existe.".formatted(normalizado));
		}
	}

	/** Nadie se quita a sí mismo el acceso, así siempre queda al menos un administrador: quien hace el cambio. */
	public Usuario actualizar(long id, String nombre, Rol rol, boolean activo, long idActor) {
		Usuario usuario = obtener(id);
		if (id == idActor && (rol != usuario.getRol() || !activo)) {
			throw new ReglaNegocioException("No puedes cambiar tu propio rol ni desactivarte. Pídeselo a otro administrador.");
		}
		usuario.actualizar(nombre.strip(), rol, activo);
		return usuario;
	}

	public Usuario restablecerClave(long id, String clave) {
		validarClave(clave);
		Usuario usuario = obtener(id);
		usuario.cambiarClave(codificador.encode(clave));
		return usuario;
	}

	public void cambiarClavePropia(long id, String actual, String nueva) {
		Usuario usuario = obtener(id);
		if (!codificador.matches(actual, usuario.getClaveHash())) {
			throw new ReglaNegocioException("La contraseña actual no es correcta.");
		}
		validarClave(nueva);
		usuario.cambiarClave(codificador.encode(nueva));
	}

	private static void validarClave(String clave) {
		if (clave.length() < CLAVE_MINIMA) {
			throw new ReglaNegocioException("La contraseña debe tener al menos %d caracteres.".formatted(CLAVE_MINIMA));
		}
		if (clave.getBytes(StandardCharsets.UTF_8).length > CLAVE_MAXIMA_BYTES) {
			throw new ReglaNegocioException("La contraseña es demasiado larga. Usa hasta 70 caracteres.");
		}
	}
}
