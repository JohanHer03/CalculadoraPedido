package dev.pedidos.ventas;

import java.math.BigDecimal;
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
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;

/** Venta cobrada. La base de datos impide modificarla. */
@Entity
public class Venta {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private UUID clave;
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Usuario usuario;
	private BigDecimal total;
	private Instant creadoEn = Instant.now();
	@OneToMany(mappedBy = "venta", cascade = CascadeType.PERSIST)
	@OrderBy("id")
	private List<VentaLinea> lineas = new ArrayList<>();
	@OneToOne(mappedBy = "venta", fetch = FetchType.LAZY)
	private CancelacionVenta cancelacion;

	protected Venta() {
	}

	Venta(UUID clave, Usuario usuario, BigDecimal total) {
		this.clave = clave;
		this.usuario = usuario;
		this.total = total;
	}

	void agregar(Producto producto, int cantidad, BigDecimal precio) {
		lineas.add(new VentaLinea(this, producto, cantidad, precio));
	}

	public Long getId() {
		return id;
	}

	public Usuario getUsuario() {
		return usuario;
	}

	public BigDecimal getTotal() {
		return total;
	}

	public Instant getCreadoEn() {
		return creadoEn;
	}

	public List<VentaLinea> getLineas() {
		return lineas;
	}

	/** {@code null} si la venta sigue en pie. */
	public CancelacionVenta getCancelacion() {
		return cancelacion;
	}
}
