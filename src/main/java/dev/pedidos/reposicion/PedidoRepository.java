package dev.pedidos.reposicion;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;

public interface PedidoRepository extends JpaRepository<PedidoEnviado, Long> {

	/** Hace fila con otros envíos hasta el fin de la transacción. Leer pedidos sigue siendo posible. */
	@Modifying
	@Query(value = "lock table pedido in share row exclusive mode", nativeQuery = true)
	void bloquearEnvios();

	@Query("select p.id from PedidoEnviado p where p.clave = :clave and p.usuario.id = :idUsuario")
	Optional<Long> idPorClave(UUID clave, long idUsuario);

	@Query("select coalesce(max(p.id), 0) from PedidoEnviado p")
	long ultimo();

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select p from PedidoEnviado p where p.id = :id")
	Optional<PedidoEnviado> bloquear(long id);

	@Query("""
			select p from PedidoEnviado p join fetch p.usuario left join fetch p.receptor
			left join fetch p.cancelador
			join fetch p.lineas l join fetch l.producto
			where p.id = :id
			""")
	Optional<PedidoEnviado> conLineas(long id);

	@Query("""
			select new dev.pedidos.reposicion.UnidadesProducto(l.producto.id, sum(l.cantidad))
			from PedidoLinea l where l.pedido.recibidoEn is null and l.pedido.canceladoEn is null
			group by l.producto.id
			""")
	List<UnidadesProducto> enCamino();

	@Query(value = """
			select new dev.pedidos.reposicion.ResumenPedido(p.id, p.creadoEn, u.nombre, count(l), sum(l.cantidad),
				p.recibidoEn, p.canceladoEn)
			from PedidoEnviado p join p.usuario u join p.lineas l
			group by p.id, p.creadoEn, u.nombre, p.recibidoEn, p.canceladoEn
			order by p.id desc
			""", countQuery = "select count(p) from PedidoEnviado p")
	Page<ResumenPedido> resumenes(Pageable pagina);

	/** Los que siguen en camino, primero el más antiguo. */
	@Query("""
			select new dev.pedidos.reposicion.ResumenPedido(p.id, p.creadoEn, u.nombre, count(l), sum(l.cantidad),
				p.recibidoEn, p.canceladoEn)
			from PedidoEnviado p join p.usuario u join p.lineas l
			where p.recibidoEn is null and p.canceladoEn is null
			group by p.id, p.creadoEn, u.nombre, p.recibidoEn, p.canceladoEn
			order by p.id
			""")
	List<ResumenPedido> resumenesEnCamino();
}
