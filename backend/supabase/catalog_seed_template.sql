-- Replace placeholders with authoritative server-side catalog and approved seller mapping.
-- Amounts are integer minor units: for KES, 100 minor units = Ksh 1.00.
-- Never copy a client-supplied price into this table without an admin/catalog validation step.

-- insert into public.products (id, name, seller_uid, unit_amount_minor, currency, active)
-- values ('<APP_PRODUCT_ID>', '<PRODUCT_NAME>', '<SELLER_FIREBASE_UID>', <PRICE_MINOR>, 'kes', true);

-- Add the seller account only after provider onboarding and verification.
-- Set payouts_enabled only from a verified account.updated event (or a controlled admin verification process).
-- Set payout_schedule='daily' only after confirming that the provider account is actually configured for daily automatic payouts.
-- insert into public.seller_accounts
--   (seller_uid, provider, provider_account_id, country, currency, payouts_enabled, payout_schedule)
-- values ('<SELLER_FIREBASE_UID>', 'stripe', '<CONNECTED_ACCOUNT_ID>', 'KE', 'kes', false, 'manual');
