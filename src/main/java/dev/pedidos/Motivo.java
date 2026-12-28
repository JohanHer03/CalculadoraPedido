package dev.pedidos;

/** Explicación que escribe una persona al deshacer algo. */
public final class Motivo {

	private static final int MAXIMO = 200;

	private Motivo() {
	}

	/** @return el motivo sin espacios sobrantes */
	public static String exigir(String motivo) {
		String limpio = motivo.strip();
		if (limpio.isEmpty() || limpio.length() > MAXIMO) {
			throw new ReglaNegocioException("Explica el motivo de la cancelación, en hasta %d caracteres.".formatted(MAXIMO));
		}
		return limpio;
	}
}
