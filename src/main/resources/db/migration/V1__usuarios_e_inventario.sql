-- Permite buscar "iman" y encontrar "Imán".
create extension if not exists unaccent;

create table usuario (
	id         bigint generated always as identity primary key,
	usuario    text        not null unique check (usuario = lower(usuario) and length(usuario) between 3 and 40),
	nombre     text        not null check (length(nombre) between 1 and 80),
	clave_hash text        not null,
	rol        text        not null check (rol in ('ADMIN', 'BODEGA', 'VENDEDOR')),
	activo     boolean     not null default true,
	creado_en  timestamptz not null default now()
);

create table producto (
	id        bigint generated always as identity primary key,
	codigo    text           not null unique check (codigo = upper(codigo) and length(codigo) between 1 and 40),
	nombre    text           not null check (length(nombre) between 1 and 120),
	precio    numeric(12, 2) not null check (precio >= 0),
	activo    boolean        not null default true,
	creado_en timestamptz    not null default now()
);

-- Una fila por producto con sus dos saldos: bloquearla basta para mover unidades entre tienda y bodega.
create table existencia (
	producto_id bigint  primary key references producto (id),
	tienda      integer not null default 0 check (tienda >= 0),
	bodega      integer not null default 0 check (bodega >= 0)
);

create table movimiento (
	id               bigint generated always as identity primary key,
	producto_id      bigint      not null references producto (id),
	usuario_id       bigint      not null references usuario (id),
	ubicacion        text        not null check (ubicacion in ('TIENDA', 'BODEGA')),
	tipo             text        not null check (tipo in ('CARGA_INICIAL', 'AJUSTE')),
	cantidad         integer     not null check (cantidad <> 0),
	saldo_resultante integer     not null check (saldo_resultante >= 0),
	motivo           text        not null check (length(motivo) between 1 and 200),
	creado_en        timestamptz not null default now()
);

create index movimiento_producto_idx on movimiento (producto_id, id desc);
create index movimiento_usuario_idx on movimiento (usuario_id);

-- El historial no se corrige: un error se compensa con otro movimiento.
create function impedir_cambio_de_movimiento() returns trigger language plpgsql as $$
begin
	raise exception 'Los movimientos no se modifican ni se borran';
end;
$$;

create trigger movimiento_inmutable
	before update or delete on movimiento
	for each row execute function impedir_cambio_de_movimiento();
