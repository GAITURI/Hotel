package com.example.hotel.data.firebase

import com.example.hotel.domain.AuthRepository
import com.example.hotel.domain.AuthResult
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

class FirebaseAuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
) : AuthRepository {

    override val currentUserId: String? get() = auth.currentUser?.uid
    override val currentUserEmail: String? get() = auth.currentUser?.email

    override suspend fun signIn(email: String, password: String) =
        attempt { auth.signInWithEmailAndPassword(email, password).await() }

    override suspend fun signUp(email: String, password: String) =
        attempt { auth.createUserWithEmailAndPassword(email, password).await() }

    override suspend fun sendPasswordReset(email: String) =
        attempt { auth.sendPasswordResetEmail(email).await() }

    override fun signOut() = auth.signOut()

    private suspend fun attempt(block: suspend () -> Unit): AuthResult = try {
        block()
        AuthResult.Success
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AuthResult.Failure(e.toUserMessage())
    }

    private fun Exception.toUserMessage(): String = when (this) {
        is FirebaseAuthInvalidUserException,
        is FirebaseAuthInvalidCredentialsException -> "Invalid email or password"
        is FirebaseAuthUserCollisionException -> "An account with this email already exists"
        is FirebaseAuthWeakPasswordException -> "Password is too weak"
        is FirebaseNetworkException -> "No internet connection"
        else -> message ?: "Authentication failed"
    }
}
