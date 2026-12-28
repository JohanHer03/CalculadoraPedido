package dev.pedidos.reposicion;

import java.time.Instant;

import dev.pedidos.calculo.Parametros;
import dev.pedidos.usuarios.Usuario;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

/** Días con los que se calcula el pedido. No se modifica: cada cambio es una fila nueva y rige la última. */
@Entity
public class Ciclo {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private int diasCobertura;
	private int diasEntrega;
	private int diasSeguridad;
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Usuario usuario;
	private Instant creadoEn = Instant.now();

	protected Ciclo() {
	}

	Ciclo(int diasCobertura, int diasEntrega, int diasSeguridad, Usuario usuario) {
		this.diasCobertura = diasCobertura;
		this.diasEntrega = diasEntrega;
		this.diasSeguridad = diasSeguridad;
		this.usuario = usuario;
	}

	/** El que rige mientras nadie lo cambie: se pide los lunes, entregan los miércoles y se guardan 3 días de reserva. */
	static Ciclo inicial() {
		return new Ciclo(7, 2, 3, null);
	}

	Parametros conVentasDe(int diasVenta) {
		return new Parametros(diasVenta, diasCobertura, diasEntrega, diasSeguridad);
	}

	boolean tieneLosMismosDias(Ciclo otro) {
		return diasCobertura == otro.diasCobertura && diasEntrega == otro.diasEntrega && diasSeguridad == otro.diasSeguridad;
	}

	public int getDiasCobertura() {
		return diasCobertura;
	}

	public int getDiasEntrega() {
		return diasEntrega;
	}

	public int getDiasSeguridad() {
		return diasSeguridad;
	}

	/** Quién lo cambió, o {@code null} si es el inicial. */
	public Usuario getUsuario() {
		return usuario;
	}

	public Instant getCreadoEn() {
		return creadoEn;
	}
}
