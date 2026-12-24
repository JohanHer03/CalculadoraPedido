package dev.pedidos.inventario;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MovimientoRepository extends JpaRepository<Movimiento, Long> {

	@Query(value = "select m from Movimiento m join fetch m.usuario where m.producto.id = :idProducto order by m.id desc",
			countQuery = "select count(m) from Movimiento m where m.producto.id = :idProducto")
	Page<Movimiento> deProducto(long idProducto, Pageable pagina);
}
