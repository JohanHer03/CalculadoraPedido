package dev.pedidos.arranque;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

import dev.pedidos.DatosDePrueba;
import dev.pedidos.DatosDePrueba.Escenario;
import dev.pedidos.PruebaIntegracion;
import dev.pedidos.archivo.LectorCatalogo;
import dev.pedidos.archivo.LectorProductos;
import dev.pedidos.arranque.PropiedadesArranque.UsuarioInicial;
import dev.pedidos.inventario.ExistenciaRepository;
import dev.pedidos.inventario.InventarioService;
import dev.pedidos.reposicion.PedidoService;
import dev.pedidos.reposicion.Sugerencia;
import dev.pedidos.usuarios.Rol;
import dev.pedidos.usuarios.UsuarioRepository;
import dev.pedidos.usuarios.UsuarioService;

@PruebaIntegracion
class CargaDemoTest {

	@Autowired
	private UsuarioRepository usuarios;
	@Autowired
	private UsuarioService usuarioService;
	@Autowired
	private InventarioService inventario;
	@Autowired
	private LectorCatalogo lectorCatalogo;
	@Autowired
	private LectorProductos lectorVentas;
	@Autowired
	private ExistenciaRepository existencias;
	@Autowired
	private HistorialDemo historial;
	@Autowired
	private PedidoService pedidos;
	@Autowired
	private TransactionTemplate transaccion;
	@Autowired
	private Escenario escenario;
	@Autowired
	private JdbcClient jdbc;

	@Test
	void laDemoNaceConUnMesDeVentasQueCuadraYSugiereLoMismoQueElArchivoDeEjemplo() {
		escenario.limpiar();
		CargaInicial carga = new CargaInicial(new PropiedadesArranque(
				List.of(new UsuarioInicial("admin", "Admin", DatosDePrueba.CLAVE, Rol.ADMIN),
						new UsuarioInicial("vendedor", "Vendedor", DatosDePrueba.CLAVE, Rol.VENDEDOR)),
				new ClassPathResource("demo/catalogo-souvenirs.csv"), new ClassPathResource("static/ejemplo.csv")),
				usuarios, usuarioService, inventario, lectorCatalogo, lectorVentas, existencias, historial);

		transaccion.executeWithoutResult(estado -> {
			try {
				carga.run(null);
			}
			catch (java.io.IOException ex) {
				throw new java.io.UncheckedIOException(ex);
			}
		});

		Sugerencia sugerencia = pedidos.sugerir();
		assertThat(sugerencia.parametros().diasVenta()).isEqualTo(30);
		assertThat(sugerencia.porPedir()).hasSize(13);
		assertThat(sugerencia.porPedir()).extracting(Sugerencia.Linea::cantidad).satisfies(cantidades ->
				assertThat(cantidades.stream().mapToLong(Long::longValue).sum()).isEqualTo(189));
		assertThat(contar("""
				select count(*) from existencia e where
				e.tienda <> (select coalesce(sum(cantidad), 0) from movimiento m where m.producto_id = e.producto_id and ubicacion = 'TIENDA')
				or e.bodega <> (select coalesce(sum(cantidad), 0) from movimiento m where m.producto_id = e.producto_id and ubicacion = 'BODEGA')
				""")).as("saldos que no cuadran con sus movimientos").isZero();
		assertThat(contar("""
				select count(*) from venta v where total <> (select sum(cantidad * precio) from venta_linea where venta_id = v.id)
				""")).as("ventas cuyo total no cuadra").isZero();
		assertThat(contar("select count(*) from existencia e join producto p on p.id = e.producto_id where codigo = 'IMA-001' and tienda = 64 and bodega = 180"))
				.isEqualTo(1);
	}

	private int contar(String consulta) {
		return jdbc.sql(consulta).query(Integer.class).single();
	}
}
