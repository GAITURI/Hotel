-- Multi-provider payout recipients and Paystack hosted-checkout recovery.
-- Run after 202612240001_initial_payments.sql.
alter table public.seller_accounts drop constraint if exists seller_accounts_pkey;
alter table public.seller_accounts add constraint seller_accounts_pkey primary key (seller_uid, provider);

alter table public.orders add column if not exists provider_checkout_url text;
alter table public.orders add column if not exists provider_access_code varchar(128);
