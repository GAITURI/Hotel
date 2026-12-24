-- Hotel financial schema. Apply through Supabase SQL editor or Supabase CLI.
-- Client-facing access is intentionally denied; Render FastAPI uses a server-side DB credential.
create extension if not exists pgcrypto;

create table if not exists public.products (
  id text primary key,
  name text not null,
  seller_uid text not null,
  unit_amount_minor bigint not null check (unit_amount_minor > 0),
  currency char(3) not null,
  active boolean not null default true
);
create index if not exists ix_products_seller on public.products(seller_uid);

create table if not exists public.seller_accounts (
  seller_uid text primary key,
  provider text not null,
  provider_account_id text not null unique,
  country char(2) not null,
  currency char(3) not null,
  payouts_enabled boolean not null default false,
  payout_schedule text not null default 'manual' check (payout_schedule in ('daily','weekly','monthly','manual'))
);

create table if not exists public.orders (
  id uuid primary key default gen_random_uuid(),
  customer_uid text not null,
  seller_uid text not null,
  idempotency_key varchar(128) not null,
  request_fingerprint varchar(64) not null,
  amount_minor bigint not null check (amount_minor > 0),
  currency char(3) not null,
  order_status varchar(32) not null default 'PENDING_PAYMENT',
  payment_status varchar(32) not null default 'CREATED',
  provider varchar(32) not null,
  provider_payment_id varchar(128) unique,
  created_at timestamptz not null default now(),
  completed_at timestamptz,
  constraint uq_order_customer_idempotency unique(customer_uid, idempotency_key)
);
create index if not exists ix_orders_customer on public.orders(customer_uid);
create index if not exists ix_orders_seller_status on public.orders(seller_uid, order_status);

create table if not exists public.order_items (
  id uuid primary key default gen_random_uuid(),
  order_id uuid not null references public.orders(id) on delete cascade,
  product_id text not null,
  product_name text not null,
  quantity integer not null check (quantity between 1 and 50),
  unit_amount_minor bigint not null check (unit_amount_minor > 0),
  line_amount_minor bigint not null check (line_amount_minor > 0)
);
create index if not exists ix_order_items_order on public.order_items(order_id);

create table if not exists public.seller_ledger_entries (
  id uuid primary key default gen_random_uuid(),
  order_id uuid not null references public.orders(id),
  seller_uid text not null,
  entry_type varchar(32) not null,
  gross_amount_minor bigint not null,
  commission_amount_minor bigint not null default 0,
  net_amount_minor bigint not null,
  currency char(3) not null,
  transfer_status varchar(32) not null default 'ELIGIBLE',
  provider_transfer_id varchar(128) unique,
  created_at timestamptz not null default now(),
  constraint uq_ledger_order_type unique(order_id, entry_type)
);
create index if not exists ix_ledger_seller on public.seller_ledger_entries(seller_uid);

create table if not exists public.outbox_events (
  id uuid primary key default gen_random_uuid(),
  aggregate_id varchar(128) not null,
  event_type varchar(64) not null,
  payload jsonb not null,
  status varchar(16) not null default 'PENDING',
  attempts integer not null default 0,
  locked_at timestamptz,
  available_at timestamptz,
  last_error text,
  created_at timestamptz not null default now()
);
create index if not exists ix_outbox_status on public.outbox_events(status, created_at);

create table if not exists public.provider_events (
  id varchar(128) primary key,
  event_type varchar(128) not null,
  processed_at timestamptz not null default now()
);

create table if not exists public.payouts (
  id uuid primary key default gen_random_uuid(),
  seller_uid text not null,
  provider_payout_id varchar(128) not null unique,
  amount_minor bigint not null,
  currency char(3) not null,
  status varchar(32) not null,
  arrival_date timestamptz,
  created_at timestamptz not null default now()
);
create index if not exists ix_payouts_seller on public.payouts(seller_uid, created_at desc);

-- Backend-only financial data: no anon/authenticated client writes or reads.
-- Render connects using a server-side database credential. Do not expose service_role keys in the APK.
alter table public.products enable row level security;
alter table public.seller_accounts enable row level security;
alter table public.orders enable row level security;
alter table public.order_items enable row level security;
alter table public.seller_ledger_entries enable row level security;
alter table public.outbox_events enable row level security;
alter table public.provider_events enable row level security;
alter table public.payouts enable row level security;

revoke all on public.products, public.seller_accounts, public.orders, public.order_items,
  public.seller_ledger_entries, public.outbox_events, public.provider_events, public.payouts
  from anon, authenticated;
