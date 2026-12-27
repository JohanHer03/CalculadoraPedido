package dev.pedidos.arranque;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import dev.pedidos.archivo.LectorCatalogo;
import dev.pedidos.inventario.InventarioService;
import dev.pedidos.archivo.LectorProductos;
import dev.pedidos.calculo.Producto;
import dev.pedidos.inventario.ExistenciaRepository;
import dev.pedidos.inventario.ProductoCatalogo;
import dev.pedidos.usuarios.Rol;
import dev.pedidos.usuarios.Usuario;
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
	private final LectorProductos lectorVentas;
	private final ExistenciaRepository existencias;
	private final HistorialDemo historial;

	CargaInicial(PropiedadesArranque propiedades, UsuarioRepository usuarios, UsuarioService usuarioService,
			InventarioService inventario, LectorCatalogo lector, LectorProductos lectorVentas,
			ExistenciaRepository existencias, HistorialDemo historial) {
		this.propiedades = propiedades;
		this.usuarios = usuarios;
		this.usuarioService = usuarioService;
		this.inventario = inventario;
		this.lector = lector;
		this.lectorVentas = lectorVentas;
		this.existencias = existencias;
		this.historial = historial;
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
			List<ProductoCatalogo> catalogo = lector.leer(
					propiedades.catalogo().getFilename(), propiedades.catalogo().getContentAsByteArray());
			if (propiedades.ventas() == null) {
				inventario.importar(catalogo, idAdmin);
			}
			else {
				importarConVentas(catalogo, propiedades.ventas(), idAdmin);
			}
			log.info("Productos iniciales creados: {}", catalogo.size());
		}
	}

	private void importarConVentas(List<ProductoCatalogo> catalogo, Resource ventas, long idAdmin) throws IOException {
		inventario.importar(catalogo.stream()
				.map(fila -> new ProductoCatalogo(fila.codigo(), fila.nombre(), fila.precio(), 0, 0)).toList(), idAdmin);
		existencias.flush();
		Map<String, Integer> vendidas = lectorVentas.leer(ventas.getFilename(), ventas.getContentAsByteArray()).stream()
				.collect(Collectors.toMap(Producto::codigo, producto -> producto.ventas().intValueExact()));
		long idVendedor = usuarios.findFirstByRolAndActivoTrueOrderById(Rol.VENDEDOR)
				.map(Usuario::getId).orElse(idAdmin);
		historial.crear(catalogo, vendidas, idAdmin, idVendedor);
	}
}
