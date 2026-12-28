package dev.pedidos.resumen;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.pedidos.reposicion.Ciclo;
import dev.pedidos.reposicion.CicloService;
import dev.pedidos.reposicion.PedidoService;
import dev.pedidos.reposicion.Sugerencia;
import dev.pedidos.ventas.VentaService;

@Service
@Transactional(readOnly = true)
public class ResumenService {

	private static final int DIAS = 7;

	private final VentaService ventas;
	private final PedidoService pedidos;
	private final CicloService ciclos;

	ResumenService(VentaService ventas, PedidoService pedidos, CicloService ciclos) {
		this.ventas = ventas;
		this.pedidos = pedidos;
		this.ciclos = ciclos;
	}

	public Resumen preparar(LocalDate hoy) {
		Ciclo ciclo = ciclos.vigente();
		Sugerencia sugerencia = pedidos.sugerir();
		return new Resumen(ciclo,
				IntStream.range(0, DIAS).mapToObj(hoy::minusDays)
						.map(dia -> new Resumen.Dia(dia, ventas.totalDe(dia))).toList(),
				pedidos.enCamino().stream().map(pedido -> {
					LocalDate esperada = fecha(pedido.creadoEn()).plusDays(ciclo.getDiasEntrega());
					return new Resumen.Entrega(pedido, esperada, esperada.isBefore(hoy));
				}).toList(),
				porAgotarse(sugerencia.lineas(), ciclo.getDiasSeguridad()),
				sugerencia.porPedir());
	}

	/** Los agotados van primero y, entre iguales, los que más se venden. */
	private static List<Resumen.Faltante> porAgotarse(List<Sugerencia.Linea> lineas, int diasReserva) {
		return lineas.stream()
				.filter(linea -> tienda(linea).signum() == 0
						|| tienda(linea).compareTo(linea.ventaDiaria().multiply(BigDecimal.valueOf(diasReserva))) < 0)
				.sorted(Comparator.comparing((Sugerencia.Linea linea) -> tienda(linea).signum())
						.thenComparing(Sugerencia.Linea::ventaDiaria, Comparator.reverseOrder()))
				.map(Resumen.Faltante::new).toList();
	}

	private static BigDecimal tienda(Sugerencia.Linea linea) {
		return BigDecimal.valueOf(linea.existencia().getTienda());
	}

	private static LocalDate fecha(Instant momento) {
		return LocalDate.ofInstant(momento, ZoneId.systemDefault());
	}
}
