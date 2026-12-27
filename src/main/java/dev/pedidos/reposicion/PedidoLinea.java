package dev.pedidos.reposicion;

import dev.pedidos.inventario.Producto;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

@Entity
public class PedidoLinea {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private PedidoEnviado pedido;
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Producto producto;
	private int cantidad;
	private Integer recibida;

	protected PedidoLinea() {
	}

	PedidoLinea(PedidoEnviado pedido, Producto producto, int cantidad) {
		this.pedido = pedido;
		this.producto = producto;
		this.cantidad = cantidad;
	}

	void recibir(int unidades) {
		this.recibida = unidades;
	}

	public Producto getProducto() {
		return producto;
	}

	public int getCantidad() {
		return cantidad;
	}

	/** Unidades que llegaron, o {@code null} si el pedido sigue en camino. */
	public Integer getRecibida() {
		return recibida;
	}
}
