package dev.pedidos.inventario;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;

/** Saldos actuales de un producto. Solo {@link InventarioService} los cambia, siempre junto con un movimiento. */
@Entity
public class Existencia {

	@Id
	private Long id;
	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@MapsId
	@JoinColumn(name = "producto_id")
	private Producto producto;
	private int tienda;
	private int bodega;

	protected Existencia() {
	}

	Existencia(Producto producto) {
		this.producto = producto;
	}

	public int saldo(Ubicacion ubicacion) {
		return switch (ubicacion) {
			case TIENDA -> tienda;
			case BODEGA -> bodega;
		};
	}

	void fijarSaldo(Ubicacion ubicacion, int saldo) {
		switch (ubicacion) {
			case TIENDA -> tienda = saldo;
			case BODEGA -> bodega = saldo;
		}
	}

	public Producto getProducto() {
		return producto;
	}

	public int getTienda() {
		return tienda;
	}

	public int getBodega() {
		return bodega;
	}

	public int getTotal() {
		return Math.addExact(tienda, bodega);
	}
}
