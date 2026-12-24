# Hotel payments API

See [`../docs/PAYMENTS_AND_PAYOUTS_IMPLEMENTATION.md`](../docs/PAYMENTS_AND_PAYOUTS_IMPLEMENTATION.md) for the architecture, provider approval gate, data model, state machines and deployment checklist.

## Local setup

1. Create a virtual environment and install `requirements.txt`.
2. Copy `.env.example` to `.env` and set `DATABASE_URL`, `FIREBASE_PROJECT_ID`, and `FIREBASE_SERVICE_ACCOUNT_JSON`.
3. Apply `supabase/migrations/202612240001_initial_payments.sql` to the Supabase project.
4. Keep `PAYMENTS_ENABLED=false` until the payment provider confirms platform, seller-country, SDK and daily settlement eligibility.
5. Seed `products` with the server-owned catalog and `seller_accounts` with approved connected-account mappings before testing checkout/settlement.
6. Set `FIREBASE_DATABASE_URL` for the worker's legacy Realtime Database order mirror.
7. Run `uvicorn app.main:app --reload` from this directory.

Merge `firebase-database-rules.recommended.json` into the existing Realtime Database rules after reviewing other app paths. It denies client writes to `/orders` while allowing authenticated customers/sellers to read their own order mirror.

The API intentionally returns HTTP 503 for checkout and webhook operations while payments are disabled. This prevents a partially configured app from appearing to accept money.

## Worker

Run `python -m app.worker` as a Render background worker after provider credentials and seller account mappings are configured. The worker processes the transactional outbox and retries using the same transfer idempotency key.
