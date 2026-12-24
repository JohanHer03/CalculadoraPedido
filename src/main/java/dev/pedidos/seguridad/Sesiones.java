package dev.pedidos.seguridad;

import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.stereotype.Component;

/** Cierra sesiones abiertas para que un cambio de rol, clave o acceso valga de inmediato. */
@Component
public class Sesiones {

	private final SessionRegistry registro;

	Sesiones(SessionRegistry registro) {
		this.registro = registro;
	}

	public void cerrarTodas(String usuario) {
		cerrarOtras(usuario, null);
	}

	public void cerrarOtras(String usuario, String idConservada) {
		registro.getAllPrincipals().stream()
				.filter(principal -> principal instanceof UsuarioAutenticado autenticado
						&& autenticado.getUsername().equals(usuario))
				.flatMap(principal -> registro.getAllSessions(principal, false).stream())
				.filter(sesion -> !sesion.getSessionId().equals(idConservada))
				.forEach(SessionInformation::expireNow);
	}
}
