package dev.pedidos.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class FormularioAjuste {

	private int saldoVisto;
	@NotNull(message = "Escribe cuántas unidades contaste.")
	@Min(value = 0, message = "El conteo no puede ser negativo.")
	@Max(value = 999_999_999, message = "El conteo es demasiado grande.")
	private Integer conteo;
	@NotBlank(message = "Explica por qué cambia el saldo.")
	@Size(max = 200, message = "Usa hasta 200 caracteres.")
	private String motivo;

	public int getSaldoVisto() {
		return saldoVisto;
	}

	public void setSaldoVisto(int saldoVisto) {
		this.saldoVisto = saldoVisto;
	}

	public Integer getConteo() {
		return conteo;
	}

	public void setConteo(Integer conteo) {
		this.conteo = conteo;
	}

	public String getMotivo() {
		return motivo;
	}

	public void setMotivo(String motivo) {
		this.motivo = motivo;
	}
}
