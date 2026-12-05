
# Hotel App

A Kotlin-based Android hotel application undergoing modernization with Jetpack Compose, an offline-first architecture, and preparation for Kotlin Multiplatform (KMP).

## Key Changes

- **Jetpack Compose:** Migrated authentication screens to Compose with Material 3 and reusable UI components.
- **Architecture:** Introduced centralized manual dependency injection and improved separation of application responsibilities.
- **Offline-First:** Implementing Room persistence and repository-based data management alongside Retrofit.
- **Background Synchronization:** Integrated WorkManager for scheduled data refresh and improved network resilience.
- **KMP Preparation:** Establishing shared domain contracts and separating platform-specific implementations.

## Technology Stack

- Kotlin
- Jetpack Compose & Material 3
- Room Database
- Retrofit & OkHttp
- Kotlin Coroutines & Flow
- WorkManager
- Firebase Authentication & Firestore

## Current Focus

- Complete Room persistence for burgers and cart items.
- Finalize repository-based data synchronization.
- Improve offline handling and API rate-limit management.
- Complete Firebase configuration.
- Prepare shared business logic for future KMP integration.

## Summary

The project is evolving into a modular, maintainable, and resilient Android application. Current development focuses on completing offline-first data management, improving synchronization reliability, and establishing a foundation for Kotlin Multiplatform.
