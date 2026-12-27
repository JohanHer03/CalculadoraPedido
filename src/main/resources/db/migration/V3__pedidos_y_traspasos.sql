create table pedido (
	id           bigint generated always as identity primary key,
	-- Identifica el intento de envío: repetirlo (doble clic, reintento) no crea otro pedido.
	clave        uuid        not null unique,
	usuario_id   bigint      not null references usuario (id),
	creado_en    timestamptz not null default now(),
	receptor_id  bigint      references usuario (id),
	recibido_en  timestamptz,
	check ((receptor_id is null) = (recibido_en is null))
);

create index pedido_usuario_idx on pedido (usuario_id);
create index pedido_receptor_idx on pedido (receptor_id);
create index pedido_en_camino_idx on pedido (id) where recibido_en is null;

create table pedido_linea (
	id          bigint generated always as identity primary key,
	pedido_id   bigint  not null references pedido (id),
	producto_id bigint  not null references producto (id),
	cantidad    integer not null check (cantidad > 0),
	-- Nula mientras el pedido viene en camino. Puede ser distinta de lo pedido.
	recibida    integer check (recibida >= 0),
	unique (pedido_id, producto_id)
);

create index pedido_linea_producto_idx on pedido_linea (producto_id);

alter table movimiento drop constraint movimiento_tipo_check;
alter table movimiento add constraint movimiento_tipo_check
	check (tipo in ('CARGA_INICIAL', 'AJUSTE', 'VENTA', 'RECEPCION', 'TRASPASO'));
