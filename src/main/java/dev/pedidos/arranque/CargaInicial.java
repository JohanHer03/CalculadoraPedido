package dev.pedidos.arranque;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import dev.pedidos.archivo.LectorCatalogo;
import dev.pedidos.inventario.InventarioService;
import dev.pedidos.inventario.ResultadoImportacion;
import dev.pedidos.usuarios.Rol;
import dev.pedidos.usuarios.UsuarioRepository;
import dev.pedidos.usuarios.UsuarioService;

/** Prepara una base vacía. Si ya hay usuarios no hace nada, así que reiniciar nunca repite la carga. */
@Component
@EnableConfigurationProperties(PropiedadesArranque.class)
class CargaInicial implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(CargaInicial.class);

	private final PropiedadesArranque propiedades;
	private final UsuarioRepository usuarios;
	private final UsuarioService usuarioService;
	private final InventarioService inventario;
	private final LectorCatalogo lector;

	CargaInicial(PropiedadesArranque propiedades, UsuarioRepository usuarios, UsuarioService usuarioService,
			InventarioService inventario, LectorCatalogo lector) {
		this.propiedades = propiedades;
		this.usuarios = usuarios;
		this.usuarioService = usuarioService;
		this.inventario = inventario;
		this.lector = lector;
	}

	@Override
	@Transactional
	public void run(ApplicationArguments args) throws IOException {
		if (usuarios.count() > 0) {
			return;
		}
		if (propiedades.usuarios().isEmpty()) {
			log.warn("No hay usuarios y nadie podrá entrar. Define ARRANQUE_USUARIOS_0_USUARIO, _NOMBRE, _CLAVE y _ROL=ADMIN.");
			return;
		}
		if (propiedades.usuarios().getFirst().rol() != Rol.ADMIN) {
			throw new IllegalStateException("El primer usuario de arranque debe tener el rol ADMIN");
		}
		propiedades.usuarios().forEach(inicial ->
				usuarioService.crear(inicial.usuario(), inicial.nombre(), inicial.clave(), inicial.rol()));
		log.info("Usuarios iniciales creados: {}", propiedades.usuarios().size());
		if (propiedades.catalogo() != null) {
			long idAdmin = usuarios.findFirstByRolAndActivoTrueOrderById(Rol.ADMIN).orElseThrow().getId();
			ResultadoImportacion resultado = inventario.importar(lector.leer(
					propiedades.catalogo().getFilename(), propiedades.catalogo().getContentAsByteArray()), idAdmin);
			log.info("Productos iniciales creados: {}", resultado.nuevos());
		}
	}
}
