const $ = (id) => document.getElementById(id);
const numero = new Intl.NumberFormat('es-MX', { maximumFractionDigits: 3 });
const plural = (cantidad, uno, varios) => `${numero.format(cantidad)} ${cantidad === 1 ? uno : varios}`;

let pedido = null;

$('formulario').addEventListener('submit', (evento) => {
	evento.preventDefault();
	const archivo = $('archivo').files[0];
	if (!archivo) {
		mostrarAviso('Elige un archivo .csv o .xlsx, o prueba con los datos de ejemplo.');
		return;
	}
	calcular(archivo);
});

$('ejemplo').addEventListener('click', async () => {
	try {
		const respuesta = await fetch('ejemplo.csv');
		if (!respuesta.ok) throw new Error(respuesta.statusText);
		await calcular(new File([await respuesta.blob()], 'ejemplo.csv'));
	} catch {
		mostrarAviso('No se pudieron cargar los datos de ejemplo. Revisa tu conexión e inténtalo otra vez.');
	}
});

$('archivo').addEventListener('change', () => {
	$('nombre-archivo').textContent = $('archivo').files[0]?.name ?? 'Elige o arrastra tu archivo';
	ocultarAviso();
});
for (const tipo of ['dragenter', 'dragover']) $('zona').addEventListener(tipo, () => $('zona').classList.add('encima'));
for (const tipo of ['dragleave', 'drop']) $('zona').addEventListener(tipo, () => $('zona').classList.remove('encima'));
$('solo-pedir').addEventListener('change', pintarLineas);
$('descargar').addEventListener('click', descargar);

async function calcular(archivo) {
	if (!$('formulario').checkValidity()) {
		mostrarAviso('Los días van de 1 a 365. La entrega y la reserva pueden ser 0.');
		return;
	}
	const datos = new FormData();
	datos.append('archivo', archivo);
	for (const campo of ['diasVenta', 'diasCobertura', 'diasEntrega', 'diasSeguridad']) datos.append(campo, $(campo).value);

	ocupado(true);
	ocultarAviso();
	try {
		const respuesta = await fetch('api/v1/pedidos/calculo', { method: 'POST', body: datos });
		const cuerpo = await respuesta.json();
		if (!respuesta.ok) {
			mostrarAviso(cuerpo.detail ?? 'No se pudo calcular el pedido.', cuerpo.errores);
			return;
		}
		pedido = cuerpo;
		mostrarPedido();
	} catch {
		mostrarAviso('No hubo respuesta del servidor. Revisa tu conexión e inténtalo otra vez.');
	} finally {
		ocupado(false);
	}
}

function ocupado(si) {
	$('calcular').disabled = si;
	$('ejemplo').disabled = si;
}

function mostrarAviso(texto, errores = []) {
	$('resultado').hidden = true;
	$('aviso-texto').textContent = texto;
	$('aviso-lista').replaceChildren(...errores.map(({ fila, mensaje }) => crear('li', '', `Fila ${fila}: ${mensaje}`)));
	$('aviso').hidden = false;
	mostrarEnPantalla($('aviso'), 'nearest');
}

function ocultarAviso() {
	$('aviso').hidden = true;
}

function mostrarPedido() {
	const { resumen, parametros } = pedido;
	$('titulo-resultado').textContent = resumen.productosPorPedir === 0
		? 'No hace falta pedir nada'
		: `Pide ${plural(resumen.unidadesPorPedir, 'unidad', 'unidades')} de ${plural(resumen.productosPorPedir, 'producto', 'productos')}`;
	$('detalle-resultado').textContent =
		`Revisamos ${plural(resumen.productos, 'producto', 'productos')} para cubrir ${plural(objetivo(parametros), 'día', 'días')} de venta: hasta la entrega del siguiente pedido, más la reserva.`;
	$('descargar').hidden = resumen.productosPorPedir === 0;
	pintarLineas();
	$('resultado').hidden = false;
	$('resultado').focus({ preventScroll: true });
	mostrarEnPantalla($('resultado'), 'start');
}

function mostrarEnPantalla(elemento, block) {
	const suave = !matchMedia('(prefers-reduced-motion: reduce)').matches;
	elemento.scrollIntoView({ behavior: suave ? 'smooth' : 'auto', block });
}

/** Primero lo más urgente: lo que se acaba antes. Lo que no se vende va al final. */
function pintarLineas() {
	const urgencia = (linea) => linea.diasInventario ?? Infinity;
	const lineas = pedido.lineas
		.filter((linea) => !$('solo-pedir').checked || linea.cantidad > 0)
		.sort((a, b) => (urgencia(a) === urgencia(b) ? b.cantidad - a.cantidad : urgencia(a) - urgencia(b)));
	$('lineas').replaceChildren(...lineas.map(crearFila));
}

function crearFila(linea) {
	const fila = document.createElement('tr');

	const producto = crear('td', 'producto');
	producto.append(crear('div', 'nombre', linea.producto), crear('div', 'codigo', linea.codigo));

	const venta = crear('td', 'numero dato', numero.format(linea.ventaDiaria));
	venta.dataset.nombre = 'Venta por día';
	const stock = crear('td', 'numero dato', numero.format(linea.stock));
	stock.dataset.nombre = 'Stock';

	const pedir = crear('td', 'numero pedir');
	pedir.append(linea.cantidad > 0
		? crear('span', 'etiqueta', numero.format(linea.cantidad))
		: crear('span', 'nada', 'Nada'));

	fila.append(producto, venta, stock, crearDuracion(linea), pedir);
	return fila;
}

function crearDuracion(linea) {
	const celda = crear('td', 'duracion');
	const texto = {
		AGOTADO: 'Agotado',
		SIN_VENTAS: 'Sin ventas en el periodo',
	}[linea.estado] ?? plural(linea.diasInventario, 'día', 'días');

	if (linea.estado !== 'SIN_VENTAS') {
		const meta = objetivo(pedido.parametros);
		const conStock = Math.min(linea.diasInventario / meta, 1) * 100;
		const barra = crear('div', 'barra');
		barra.setAttribute('aria-hidden', 'true');
		barra.append(tramo('stock', conStock), tramo('pedido', linea.cantidad > 0 ? 100 - conStock : 0));
		celda.append(barra);
	}
	celda.append(crear('div', `texto-duracion${linea.estado === 'AGOTADO' ? ' agotado' : ''}`, texto));
	return celda;
}

function tramo(clase, porcentaje) {
	const elemento = crear('span', clase);
	elemento.style.width = `${porcentaje}%`;
	return elemento;
}

function objetivo({ diasCobertura, diasEntrega, diasSeguridad }) {
	return diasCobertura + diasEntrega + diasSeguridad;
}

function crear(etiqueta, clase = '', texto = '') {
	const elemento = document.createElement(etiqueta);
	if (clase) elemento.className = clase;
	elemento.textContent = texto;
	return elemento;
}

function descargar() {
	const filas = pedido.lineas
		.filter((linea) => linea.cantidad > 0)
		.map((linea) => [linea.codigo, linea.producto, linea.cantidad].map(celdaCsv).join(','));
	// La marca BOM hace que Excel muestre bien los acentos.
	const csv = '\uFEFF' + ['codigo,producto,cantidad', ...filas].join('\r\n');
	const enlace = document.createElement('a');
	enlace.href = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }));
	enlace.download = 'pedido.csv';
	enlace.click();
	setTimeout(() => URL.revokeObjectURL(enlace.href), 1000);
}

/** El apóstrofo evita que Excel ejecute como fórmula un texto que empieza con =, +, - o @. */
function celdaCsv(valor) {
	const texto = String(valor).replace(/^(?=[=+\-@\t\r])/, "'");
	return /[",\r\n]/.test(texto) ? `"${texto.replaceAll('"', '""')}"` : texto;
}
