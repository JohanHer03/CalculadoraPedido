package dev.pedidos.inventario;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

public interface ExistenciaRepository extends JpaRepository<Existencia, Long> {

	@Query(value = """
			select e from Existencia e join fetch e.producto p
			where (p.activo = true or :conInactivos = true)
			and (cast(function('unaccent', lower(p.nombre)) as string)
					like concat('%', cast(function('unaccent', lower(:texto)) as string), '%')
				or lower(p.codigo) like concat('%', lower(:texto), '%'))
			order by p.nombre, p.id
			""", countQuery = """
			select count(p) from Producto p
			where (p.activo = true or :conInactivos = true)
			and (cast(function('unaccent', lower(p.nombre)) as string)
					like concat('%', cast(function('unaccent', lower(:texto)) as string), '%')
				or lower(p.codigo) like concat('%', lower(:texto), '%'))
			""")
	Page<Existencia> buscar(String texto, boolean conInactivos, Pageable pagina);

	@Query("select e from Existencia e join fetch e.producto where e.id = :id")
	Optional<Existencia> conProducto(long id);

	@Query("select e from Existencia e join fetch e.producto p where e.id in :ids order by p.nombre, p.id")
	List<Existencia> conProductos(Collection<Long> ids);

	@Query("select e from Existencia e join fetch e.producto p where p.activo = true order by p.nombre, p.id")
	List<Existencia> activas();

	/** Productos con unidades en bodega; primero los que menos tienen en tienda. */
	@Query(value = """
			select e from Existencia e join fetch e.producto p
			where p.activo = true and e.bodega > 0
			and (cast(function('unaccent', lower(p.nombre)) as string)
					like concat('%', cast(function('unaccent', lower(:texto)) as string), '%')
				or lower(p.codigo) like concat('%', lower(:texto), '%'))
			order by e.tienda, p.nombre, p.id
			""", countQuery = """
			select count(e) from Existencia e join e.producto p
			where p.activo = true and e.bodega > 0
			and (cast(function('unaccent', lower(p.nombre)) as string)
					like concat('%', cast(function('unaccent', lower(:texto)) as string), '%')
				or lower(p.codigo) like concat('%', lower(:texto), '%'))
			""")
	Page<Existencia> conBodega(String texto, Pageable pagina);

	/** Bloquea los saldos del producto hasta el fin de la transacción: los cambios simultáneos hacen fila. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select e from Existencia e where e.id = :id")
	Optional<Existencia> bloquear(long id);

	/** Siempre en el mismo orden, para que dos ventas con productos en común no se bloqueen entre sí. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select e from Existencia e where e.id in :ids order by e.id")
	List<Existencia> bloquearTodas(Collection<Long> ids);
}
