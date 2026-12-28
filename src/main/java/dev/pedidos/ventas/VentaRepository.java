package dev.pedidos.ventas;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface VentaRepository extends JpaRepository<Venta, Long> {

	@Query("select v.id from Venta v where v.clave = :clave and v.usuario.id = :idUsuario")
	Optional<Long> idPorClave(UUID clave, long idUsuario);

	@Query("""
			select v from Venta v join fetch v.usuario join fetch v.lineas l join fetch l.producto
			left join fetch v.cancelacion c left join fetch c.usuario
			where v.id = :id and (:deTodos = true or v.usuario.id = :idUsuario)
			""")
	Optional<Venta> conLineas(long id, boolean deTodos, long idUsuario);

	@Query("""
			select new dev.pedidos.ventas.UnidadesVendidas(l.producto.id, sum(l.cantidad))
			from VentaLinea l where l.venta.id = :id
			group by l.producto.id
			""")
	List<UnidadesVendidas> unidadesDe(long id);

	@Query("select min(v.creadoEn) from Venta v left join v.cancelacion c where c is null")
	Optional<Instant> primera();

	@Query("""
			select new dev.pedidos.ventas.UnidadesVendidas(l.producto.id, sum(l.cantidad))
			from VentaLinea l join l.venta v left join v.cancelacion c
			where c is null and v.creadoEn >= :desde and v.creadoEn < :hasta
			group by l.producto.id
			""")
	List<UnidadesVendidas> unidadesEntre(Instant desde, Instant hasta);

	@Query(value = """
			select new dev.pedidos.ventas.ResumenVenta(v.id, v.creadoEn, u.nombre, sum(l.cantidad), v.total,
				case when c.ventaId is null then false else true end)
			from Venta v join v.usuario u join v.lineas l left join v.cancelacion c
			where v.creadoEn >= :desde and v.creadoEn < :hasta and (:deTodos = true or u.id = :idUsuario)
			group by v.id, v.creadoEn, u.nombre, v.total, c.ventaId
			order by v.id desc
			""", countQuery = """
			select count(v) from Venta v
			where v.creadoEn >= :desde and v.creadoEn < :hasta and (:deTodos = true or v.usuario.id = :idUsuario)
			""")
	Page<ResumenVenta> entre(Instant desde, Instant hasta, boolean deTodos, long idUsuario, Pageable pagina);

	@Query("""
			select new dev.pedidos.ventas.TotalVentas(count(v), coalesce(sum(v.total), 0))
			from Venta v left join v.cancelacion c
			where c is null and v.creadoEn >= :desde and v.creadoEn < :hasta and (:deTodos = true or v.usuario.id = :idUsuario)
			""")
	TotalVentas totalEntre(Instant desde, Instant hasta, boolean deTodos, long idUsuario);
}
