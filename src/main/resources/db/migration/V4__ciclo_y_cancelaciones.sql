-- Cada cambio agrega una fila y rige la última. Sin filas se usa el ciclo inicial, definido en la aplicación.
create table ciclo (
	id             bigint generated always as identity primary key,
	dias_cobertura integer     not null check (dias_cobertura between 1 and 60),
	dias_entrega   integer     not null check (dias_entrega between 0 and 60),
	dias_seguridad integer     not null check (dias_seguridad between 0 and 60),
	usuario_id     bigint      not null references usuario (id),
	creado_en      timestamptz not null default now()
);

create index ciclo_usuario_idx on ciclo (usuario_id);

alter table pedido
	add column cancelador_id bigint references usuario (id),
	add column cancelado_en timestamptz,
	add column motivo_cancelacion text check (length(motivo_cancelacion) between 1 and 200),
	add constraint pedido_cancelacion_completa
		check (num_nulls(cancelador_id, cancelado_en, motivo_cancelacion) in (0, 3)),
	add constraint pedido_recibido_o_cancelado check (recibido_en is null or cancelado_en is null);

create index pedido_cancelador_idx on pedido (cancelador_id);
drop index pedido_en_camino_idx;
create index pedido_en_camino_idx on pedido (id) where recibido_en is null and cancelado_en is null;

-- La venta no se toca: su cancelación es otro registro, y la clave primaria impide cancelarla dos veces.
create table cancelacion_venta (
	venta_id   bigint primary key references venta (id),
	usuario_id bigint      not null references usuario (id),
	motivo     text        not null check (length(motivo) between 1 and 200),
	creado_en  timestamptz not null default now()
);

create index cancelacion_venta_usuario_idx on cancelacion_venta (usuario_id);

create trigger cancelacion_venta_inmutable
	before update or delete on cancelacion_venta
	for each row execute function impedir_cambio_de_venta();

alter table movimiento drop constraint movimiento_tipo_check;
alter table movimiento add constraint movimiento_tipo_check
	check (tipo in ('CARGA_INICIAL', 'AJUSTE', 'VENTA', 'RECEPCION', 'TRASPASO', 'CANCELACION'));
