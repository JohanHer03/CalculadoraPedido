package dev.pedidos.resumen;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import dev.pedidos.reposicion.Ciclo;
import dev.pedidos.reposicion.ResumenPedido;
import dev.pedidos.reposicion.Sugerencia;
import dev.pedidos.ventas.TotalVentas;

/**
 * Lo que el administrador revisa cada día.
 *
 * @param dias     ventas de los últimos días; el primero es hoy
 * @param porAgotarse productos que se acaban en tienda, primero los más urgentes
 * @param porPedir productos que la calculadora sugiere pedir
 */
public record Resumen(Ciclo ciclo, List<Dia> dias, List<Entrega> entregas, List<Faltante> porAgotarse,
		List<Sugerencia.Linea> porPedir) {

	public TotalVentas periodo() {
		return new TotalVentas(dias.stream().mapToLong(dia -> dia.cobrado().ventas()).sum(),
				dias.stream().map(dia -> dia.cobrado().total()).reduce(BigDecimal.ZERO, BigDecimal::add));
	}

	public long unidadesPorPedir() {
		return porPedir.stream().mapToLong(Sugerencia.Linea::cantidad).sum();
	}

	public record Dia(LocalDate fecha, TotalVentas cobrado) {
	}

	/** Pedido en camino y el día en que debería llegar. */
	public record Entrega(ResumenPedido pedido, LocalDate esperada, boolean atrasada) {
	}

	/** Producto con menos unidades en tienda que las que se venden en los días de reserva. */
	public record Faltante(Sugerencia.Linea linea) {

		public Accion accion() {
			if (linea.existencia().getBodega() > 0) {
				return Accion.PASAR;
			}
			return linea.enCamino() > 0 ? Accion.ESPERAR : Accion.PEDIR;
		}
	}

	public enum Accion {
		PASAR, ESPERAR, PEDIR
	}
}
