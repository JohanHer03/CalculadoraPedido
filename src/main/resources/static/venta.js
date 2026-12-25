"use strict";

// Al cambiar una cantidad se guarda sola, para que el total esté al día antes de cobrar.
document.getElementById("venta").addEventListener("change", (evento) => {
	if (evento.target.type === "number") {
		evento.currentTarget.requestSubmit(document.getElementById("guardar-cantidades"));
	}
});

// La búsqueda anterior queda seleccionada: escribir la reemplaza.
document.getElementById("buscar").select();
