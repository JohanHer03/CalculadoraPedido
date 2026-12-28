package dev.pedidos.ventas;

import java.time.Instant;

import dev.pedidos.usuarios.Usuario;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;

/** Una venta no se modifica: cancelarla agrega este registro. La base de datos impide cambiarlo. */
@Entity
public class CancelacionVenta {

	@Id
	private Long ventaId;
	@MapsId
	@OneToOne(fetch = FetchType.LAZY, optional = false)
	private Venta venta;
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Usuario usuario;
	private String motivo;
	private Instant creadoEn = Instant.now();

	protected CancelacionVenta() {
	}

	CancelacionVenta(Venta venta, Usuario usuario, String motivo) {
		this.venta = venta;
		this.usuario = usuario;
		this.motivo = motivo;
	}

	public Usuario getUsuario() {
		return usuario;
	}

	public String getMotivo() {
		return motivo;
	}

	public Instant getCreadoEn() {
		return creadoEn;
	}
}
