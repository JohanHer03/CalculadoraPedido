package dev.pedidos.inventario;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductoRepository extends JpaRepository<Producto, Long> {

	List<Producto> findByCodigoIn(Collection<String> codigos);
}
