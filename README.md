# Surtido

Sistema de inventario para una tienda de souvenirs que responde una pregunta: **¿cuánto hay que pedir?**

Cubre el ciclo completo: la venta baja el saldo de tienda, el sistema sugiere el pedido, bodega lo recibe y lo pasa a tienda.
Cada cambio de saldo queda registrado.

**Tecnologías:** Java 21, Spring Boot 4, Spring Security, JPA, PostgreSQL, Flyway, Thymeleaf, JUnit, Testcontainers, Docker y GitHub Actions.

## Pruébalo

Solo necesitas Docker:

```
docker compose up --build
```

- <http://localhost:8080>: calculadora de pedidos, sin iniciar sesión.
- <http://localhost:8080/productos>: el sistema, con 40 souvenirs y un mes de ventas, todo ficticio.
- <http://localhost:8080/docs>: documentación de la API.

Entra con uno de estos usuarios de prueba:

| Rol | Usuario | Contraseña | Qué probar |
|---|---|---|---|
| Bodega | `bodega` | `demo-bodega-2026` | Recibir el pedido y pasar unidades a tienda |
| Vendedor | `vendedor` | `demo-vendedor-2026` | Vender y preparar el pedido de la semana |

Solo existen en el perfil `demo`, con datos ficticios.

`docker compose down -v` borra los datos para empezar de cero.

## Quién hace qué

| | Administrador | Bodega | Vendedor |
|---|:-:|:-:|:-:|
| Ver productos y saldos | ✓ | ✓ | ✓ |
| Ajustar el saldo de bodega | ✓ | ✓ | |
| Ajustar el saldo de tienda | ✓ | | |
| Ver el historial de movimientos | ✓ | ✓ | |
| Vender | ✓ | | ✓ |
| Ver las ventas | Todas | | Las suyas |
| Preparar y enviar el pedido | ✓ | | ✓ |
| Ver los pedidos | ✓ | ✓ | ✓ |
| Recibir el pedido y pasar unidades a tienda | ✓ | ✓ | |
| Agregar, editar e importar productos | ✓ | | |
| Crear usuarios y cambiar sus roles | ✓ | | |

## Avance

- [x] Calculadora de pedidos con archivo CSV o Excel
- [x] Etapa 1: usuarios, roles, productos y saldos con historial
- [x] Etapa 2: ventas que descuentan el saldo de tienda
- [x] Etapa 3: pedido con datos reales, recepción y traspaso de bodega a tienda
- [ ] Etapa 4: configuración, cancelaciones y resumen general

## La regla del pedido

```
venta diaria = ventas / días de venta
objetivo     = venta diaria × (días de cobertura + días de entrega + días de seguridad)
pedido       = objetivo − stock, hacia arriba y nunca menor que cero
```

Ejemplo: se vendieron 300 unidades en 30 días y quedan 40. Si se pide cada lunes y entregan el miércoles, el
pedido debe alcanzar hasta el miércoles de la otra semana: 7 + 2 días, más 3 de seguridad. Se necesitan
10 × 12 = 120, así que se piden **80**.

Dentro del sistema, el stock es lo que hay en tienda, en bodega y en camino. Las ventas son las de los últimos 30 días
completos, o menos si la tienda lleva poco tiempo registrada.

## Decisiones

- **Ningún saldo cambia sin rastro.** Cada cambio guarda un movimiento en la misma transacción, y la base de datos
  impide modificarlos o borrarlos.
- **Dos personas no se pisan.** El producto se bloquea mientras cambia su saldo. Además, un conteo se rechaza si el
  saldo cambió desde que la persona lo vio, en vez de borrar en silencio el trabajo de otra.
- **No se vende más de lo que hay.** Al cobrar se bloquean los productos de la venta, siempre en el mismo orden para que
  dos ventas simultáneas no se traben. Si uno no alcanza, no se vende ninguno.
- **Un doble clic no cobra dos veces.** Cada venta lleva una clave única: repetir el cobro lleva a la misma venta.
- **No se pide dos veces lo mismo.** Lo que viene en camino cuenta como stock. Si alguien envía un pedido mientras otra
  persona prepara el suyo, el segundo se rechaza para que revise las cantidades.
- **Se recibe lo que llegó, no lo que se pidió.** Lo que faltó deja de estar en camino y vuelve a sugerirse.
- **Se cobra el total que se vio.** Si un precio cambió mientras tanto, se muestra el nuevo total antes de cobrar.
- **Reimportar el catálogo no toca los saldos.** Un archivo viejo no debe deshacer la operación del día.
- **Los cambios de acceso valen de inmediato.** Al desactivar a alguien, o cambiar su rol o contraseña, se cierran sus sesiones.
- **Una ruta nueva nace cerrada** hasta que se decide qué roles pueden usarla.
- **Una sola división, al final del cálculo.** Redondear antes la venta diaria haría pedir unidades de más.
- **No adivinar números.** `1,200` puede ser 1200 o 1.2 según el país, así que se pide escribirlo sin separador de miles.

## Archivos

La primera fila lleva los encabezados. El orden no importa y las columnas adicionales se ignoran. Se acepta CSV y
`.xlsx`, hasta 5 MB. Los errores se muestran con su número de fila.

| Para | Columnas | Ejemplo |
|---|---|---|
| Calculadora | `codigo`, `producto`, `ventas`, `stock` | [ejemplo.csv](src/main/resources/static/ejemplo.csv) |
| Catálogo | `codigo`, `producto`, `precio`, `tienda`, `bodega` | [catalogo-souvenirs.csv](src/main/resources/demo/catalogo-souvenirs.csv) |

## API de la calculadora

```
curl -F archivo=@src/main/resources/static/ejemplo.csv \
     -F diasVenta=30 -F diasCobertura=7 -F diasEntrega=2 -F diasSeguridad=3 \
     http://localhost:8080/api/v1/pedidos/calculo
```

Los errores usan `application/problem+json`.

## Desarrollo

Con Java 21 y Docker:

```
docker compose up -d db
./mvnw spring-boot:run -Dspring-boot.run.profiles=demo
```

`./mvnw verify` corre las pruebas. Las de integración crean su propio PostgreSQL con Testcontainers.

## Uso con datos reales

No uses el perfil `demo`: sus contraseñas son públicas. Define la base de datos y el primer administrador con
variables de entorno:

| Variable | Ejemplo |
|---|---|
| `DATABASE_URL` | `jdbc:postgresql://servidor:5432/pedidos` |
| `DATABASE_USER`, `DATABASE_PASSWORD` | |
| `ARRANQUE_USUARIOS_0_USUARIO`, `_NOMBRE`, `_CLAVE` | |
| `ARRANQUE_USUARIOS_0_ROL` | `ADMIN` |
| `TZ` | `America/Bogota` |

## CI/CD

Cada pull request compila, corre las pruebas, construye la imagen, levanta el sistema con Docker Compose y comprueba
que responde. Al llegar a `main`, además publica la imagen en GitHub Container Registry.

## Límites actuales

- Las sesiones viven en memoria: al reiniciar hay que volver a entrar, y solo puede haber una instancia.
- No limita los intentos de inicio de sesión.
- Los días del ciclo (7 entre pedidos, 2 de entrega y 3 de reserva) están fijos en el sistema.
- Cada pedido se recibe una sola vez y no se puede cancelar.
- Las ventas registran solo el total: no hay formas de pago, descuentos ni cancelaciones.
- El promedio de ventas trata igual todos los días: no considera temporadas, promociones ni días sin stock.
