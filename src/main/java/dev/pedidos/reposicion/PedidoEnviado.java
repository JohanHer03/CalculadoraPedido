package dev.pedidos.reposicion;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import dev.pedidos.inventario.Producto;
import dev.pedidos.usuarios.Usuario;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

/** Pedido hecho al proveedor. Está en camino hasta que bodega lo recibe, una sola vez. */
@Entity
@Table(name = "pedido")
public class PedidoEnviado {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private UUID clave;
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Usuario usuario;
	private Instant creadoEn = Instant.now();
	@ManyToOne(fetch = FetchType.LAZY)
	private Usuario receptor;
	private Instant recibidoEn;
	@OneToMany(mappedBy = "pedido", cascade = CascadeType.PERSIST)
	@OrderBy("id")
	private List<PedidoLinea> lineas = new ArrayList<>();

	protected PedidoEnviado() {
	}

	PedidoEnviado(UUID clave, Usuario usuario) {
		this.clave = clave;
		this.usuario = usuario;
	}

	void agregar(Producto producto, int cantidad) {
		lineas.add(new PedidoLinea(this, producto, cantidad));
	}

	void recibir(Usuario receptor) {
		this.receptor = receptor;
		this.recibidoEn = Instant.now();
	}

	public boolean isEnCamino() {
		return recibidoEn == null;
	}

	public Long getId() {
		return id;
	}

	public Usuario getUsuario() {
		return usuario;
	}

	public Instant getCreadoEn() {
		return creadoEn;
	}

	public Usuario getReceptor() {
		return receptor;
	}

	public Instant getRecibidoEn() {
		return recibidoEn;
	}

	public List<PedidoLinea> getLineas() {
		return lineas;
	}
}
