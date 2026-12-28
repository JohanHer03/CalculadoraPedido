package dev.pedidos.reposicion;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.pedidos.usuarios.UsuarioRepository;

@Service
@Transactional
public class CicloService {

	private final CicloRepository ciclos;
	private final UsuarioRepository usuarios;

	CicloService(CicloRepository ciclos, UsuarioRepository usuarios) {
		this.ciclos = ciclos;
		this.usuarios = usuarios;
	}

	@Transactional(readOnly = true)
	public Ciclo vigente() {
		return ciclos.findFirstByOrderByIdDesc().orElseGet(Ciclo::inicial);
	}

	/** Vale desde la siguiente sugerencia. Los pedidos ya enviados no cambian. Guardar los mismos días no hace nada. */
	public void cambiar(int diasCobertura, int diasEntrega, int diasSeguridad, long idUsuario) {
		Ciclo nuevo = new Ciclo(diasCobertura, diasEntrega, diasSeguridad, usuarios.getReferenceById(idUsuario));
		if (!nuevo.tieneLosMismosDias(vigente())) {
			ciclos.save(nuevo);
		}
	}
}
