package dev.pedidos;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.testcontainers.postgresql.PostgreSQLContainer;

import dev.pedidos.inventario.InventarioService;
import dev.pedidos.inventario.ProductoCatalogo;
import dev.pedidos.usuarios.Rol;
import dev.pedidos.usuarios.Usuario;
import dev.pedidos.usuarios.UsuarioService;

@TestConfiguration(proxyBeanMethods = false)
public class DatosDePrueba {

	public static final String CLAVE = "clave-de-prueba";

	@Bean
	@ServiceConnection
	PostgreSQLContainer postgres() {
		return new PostgreSQLContainer("postgres:18-alpine");
	}

	@Bean
	Escenario escenario(JdbcClient jdbc, UsuarioService usuarios, InventarioService inventario) {
		return new Escenario(jdbc, usuarios, inventario);
	}

	/** Deja la base en un estado conocido antes de cada prueba. */
	public record Escenario(JdbcClient jdbc, UsuarioService usuarios, InventarioService inventario) {

		public void limpiar() {
			jdbc.sql("truncate venta_linea, venta, movimiento, existencia, producto, usuario restart identity").update();
		}

		public Usuario usuario(String usuario, Rol rol) {
			return usuarios.crear(usuario, "Nombre de " + usuario, CLAVE, rol);
		}

		public long producto(String codigo, int tienda, int bodega, Usuario autor) {
			inventario.importar(List.of(new ProductoCatalogo(codigo, "Imán " + codigo, new BigDecimal("3.50"), tienda, bodega)),
					autor.getId());
			return jdbc.sql("select id from producto where codigo = ?").param(codigo).query(Long.class).single();
		}

		public int saldo(long idProducto, String ubicacion) {
			return jdbc.sql("select case ? when 'TIENDA' then tienda else bodega end from existencia where producto_id = ?")
					.params(ubicacion, idProducto).query(Integer.class).single();
		}

		public int movimientos(long idProducto) {
			return jdbc.sql("select count(*) from movimiento where producto_id = ?").param(idProducto).query(Integer.class).single();
		}
	}
}
