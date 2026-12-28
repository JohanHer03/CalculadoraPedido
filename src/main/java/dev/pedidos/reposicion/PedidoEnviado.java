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

/** Pedido hecho al proveedor. Está en camino hasta que bodega lo recibe o alguien lo cancela, una sola vez. */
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
	@ManyToOne(fetch = FetchType.LAZY)
	private Usuario cancelador;
	private Instant canceladoEn;
	private String motivoCancelacion;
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

	void cancelar(Usuario cancelador, String motivo) {
		this.cancelador = cancelador;
		this.canceladoEn = Instant.now();
		this.motivoCancelacion = motivo;
	}

	public boolean isEnCamino() {
		return recibidoEn == null && canceladoEn == null;
	}

	public boolean isCancelado() {
		return canceladoEn != null;
	}

	/** Explica por qué un pedido que ya no está en camino no admite cambios. */
	public String avisoDeCierre() {
		return "Este pedido ya se había %s. No se cambió nada.".formatted(isCancelado() ? "cancelado" : "recibido");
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

	public Usuario getCancelador() {
		return cancelador;
	}

	public Instant getCanceladoEn() {
		return canceladoEn;
	}

	public String getMotivoCancelacion() {
		return motivoCancelacion;
	}

	public List<PedidoLinea> getLineas() {
		return lineas;
	}
}
