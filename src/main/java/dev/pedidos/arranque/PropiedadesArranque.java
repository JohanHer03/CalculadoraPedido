package dev.pedidos.arranque;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.core.io.Resource;

import dev.pedidos.usuarios.Rol;

/**
 * Datos con los que nace una base vacía.
 *
 * @param usuarios primeros usuarios; el primero debe ser administrador
 * @param catalogo archivo opcional con productos y saldos
 * @param ventas   archivo opcional con las ventas ficticias del último mes; solo para la demo
 */
@ConfigurationProperties("arranque")
record PropiedadesArranque(@DefaultValue List<UsuarioInicial> usuarios, @Nullable Resource catalogo,
		@Nullable Resource ventas) {

	record UsuarioInicial(String usuario, String nombre, String clave, Rol rol) {
	}
}
