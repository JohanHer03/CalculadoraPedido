package dev.pedidos.inventario;

import java.time.Instant;

import dev.pedidos.usuarios.Usuario;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

/** Cambio de un saldo: qué, cuánto, quién, cuándo y por qué. La base de datos impide modificarlo. */
@Entity
public class Movimiento {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Producto producto;
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Usuario usuario;
	@Enumerated(EnumType.STRING)
	private Ubicacion ubicacion;
	@Enumerated(EnumType.STRING)
	private TipoMovimiento tipo;
	private int cantidad;
	private int saldoResultante;
	private String motivo;
	private Instant creadoEn = Instant.now();

	protected Movimiento() {
	}

	Movimiento(Producto producto, Usuario usuario, Ubicacion ubicacion, TipoMovimiento tipo,
			int cantidad, int saldoResultante, String motivo) {
		this.producto = producto;
		this.usuario = usuario;
		this.ubicacion = ubicacion;
		this.tipo = tipo;
		this.cantidad = cantidad;
		this.saldoResultante = saldoResultante;
		this.motivo = motivo;
	}

	public Usuario getUsuario() {
		return usuario;
	}

	public Ubicacion getUbicacion() {
		return ubicacion;
	}

	public TipoMovimiento getTipo() {
		return tipo;
	}

	public int getCantidad() {
		return cantidad;
	}

	public int getSaldoResultante() {
		return saldoResultante;
	}

	public String getMotivo() {
		return motivo;
	}

	public Instant getCreadoEn() {
		return creadoEn;
	}
}
