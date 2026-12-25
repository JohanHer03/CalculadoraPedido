create table venta (
	id         bigint generated always as identity primary key,
	-- Identifica el intento de cobro: repetirlo (doble clic, reintento) no crea otra venta.
	clave      uuid           not null unique,
	usuario_id bigint         not null references usuario (id),
	total      numeric(19, 2) not null check (total >= 0),
	creado_en  timestamptz    not null default now()
);

create index venta_creado_idx on venta (creado_en);
create index venta_usuario_idx on venta (usuario_id, creado_en);

create table venta_linea (
	id          bigint generated always as identity primary key,
	venta_id    bigint         not null references venta (id),
	producto_id bigint         not null references producto (id),
	cantidad    integer        not null check (cantidad > 0),
	-- El precio cobrado ese día: cambiar el del catálogo no altera las ventas anteriores.
	precio      numeric(12, 2) not null check (precio >= 0),
	unique (venta_id, producto_id)
);

create index venta_linea_producto_idx on venta_linea (producto_id);

create function impedir_cambio_de_venta() returns trigger language plpgsql as $$
begin
	raise exception 'Las ventas no se modifican ni se borran';
end;
$$;

create trigger venta_inmutable
	before update or delete on venta
	for each row execute function impedir_cambio_de_venta();

create trigger venta_linea_inmutable
	before update or delete on venta_linea
	for each row execute function impedir_cambio_de_venta();

alter table movimiento drop constraint movimiento_tipo_check;
alter table movimiento add constraint movimiento_tipo_check check (tipo in ('CARGA_INICIAL', 'AJUSTE', 'VENTA'));
