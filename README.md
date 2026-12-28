
# Hotel App

A Kotlin Android hotel application for browsing meals, managing a cart, authenticating users, and completing secure payments. The app is built around shared Compose UI, manual dependency injection, repository boundaries, and a server-mediated payment workflow.

## Development Milestones

### Milestone 1 — Offline-First Data Management

The first milestone established a resilient menu and cart foundation using a repository pattern with Retrofit and Kotlin coroutines. Room entities, DAOs, stale-data checks, a daily API quota guard, Kotlin Flow observations, and a WorkManager refresh worker were introduced so menu data could be read locally and synchronized in the background. The earlier local Room implementation has since been replaced as the active architecture moves toward server-owned catalog and order data, but this milestone defined the offline-first and synchronization principles used throughout the app.

### Milestone 2 — Glide Image Delivery

Glide is integrated as the Android image-loading layer for meal, cart, and home images. A custom `MyAppGlideModule` registers an OkHttp-backed model loader, keeping image downloads separate from RapidAPI request headers. The Compose integration uses the shared `RemoteImage` expectation and Android Glide implementation, with loading and failure placeholders supplied from the app's Compose resources. This gives menu cards, popular-item previews, and cart rows consistent image caching and fallback behavior.

### Milestone 3 — Paystack and Stripe Payment Workflow

The app now uses a FastAPI checkout API instead of calling payment providers directly from Android. The Android repository authenticates with Firebase, sends the cart and selected payment method to the backend, and stores provider-neutral checkout session state for recovery. M-Pesa through Paystack uses an STK prompt, Paystack card payments open a secure browser checkout URL, and Stripe card payments use the native Android `PaymentSheet` after receiving a server-created PaymentIntent. The app polls or refreshes payment status, recovers pending sessions after restarts, and leaves the cart intact until server-confirmed success.

### Milestone 4 — Jetpack Compose UI

The user interface has moved to Jetpack Compose and Material 3. Authentication, navigation, home, menu, cart, payment selection, and status surfaces are composed from shared Kotlin UI modules, with Material 3 previews and hoisted state from shared ViewModels. The Android target provides platform adapters for Compose back handling and Glide, while manual dependency injection in `AppContainer` connects shared repository contracts to Firebase, Retrofit, connectivity, and checkout implementations. The shared module is structured for future Kotlin Multiplatform expansion.

## Technology Stack

- Kotlin and Kotlin Coroutines
- Jetpack Compose, Material 3, and Compose Resources
- Kotlin Multiplatform shared module
- Retrofit and OkHttp
- Glide with Compose integration
- Firebase Authentication and Realtime Database
- Firebase Cloud Messaging
- FastAPI payments backend
- PostgreSQL/Supabase
- Paystack, M-Pesa, and Stripe
- WorkManager and Android Connectivity APIs

## Architecture Highlights

- Shared domain contracts and ViewModels keep UI independent of Android-only implementations.
- `AppContainer` provides manual dependency injection from Android adapters to shared interfaces.
- Retrofit repositories handle remote menu data behind repository boundaries.
- `RemoteImage` provides platform-specific image loading, currently implemented with Glide on Android.
- Checkout sessions and payment status are managed through the authenticated backend.
- Payment secrets remain on the server; Android builds expose only publishable/configuration values.

## Current Focus

- Finalize provider approval and live-credential configuration.
- Verify server-confirmed M-Pesa, Paystack, and Stripe state transitions.
- Harden payment recovery, reconciliation, and error handling.
- Complete Firebase and backend deployment configuration.
