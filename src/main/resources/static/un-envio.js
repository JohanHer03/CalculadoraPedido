"use strict";

// Ignora el segundo clic en «Enviar». El servidor también rechaza repetidos: esto solo evita un mensaje confuso.
for (const formulario of document.querySelectorAll("form[data-un-envio]")) {
	let enviado = false;
	formulario.addEventListener("submit", (evento) => {
		if (enviado) {
			evento.preventDefault();
		}
		enviado = true;
	});
	// Al volver con «Atrás» el navegador puede mostrar la página tal como quedó.
	addEventListener("pageshow", () => { enviado = false; });
}
