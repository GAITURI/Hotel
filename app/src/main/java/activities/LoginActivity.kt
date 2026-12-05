package activities

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.hotel.auth.FirebaseAuthRepository
import com.example.hotel.platform.AndroidConnectivityChecker
import com.example.hotel.ui.AuthFlow

/**
 * Launcher. Login, signup and password reset are now the shared Compose [AuthFlow];
 * the rest of the app is still XML, so on success we open BookingActivity as before.
 */
class LoginActivity : ComponentActivity() {
    private val auth by lazy { FirebaseAuthRepository() }
    private val connectivity by lazy { AndroidConnectivityChecker(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            AuthFlow(auth, connectivity, onSignedIn = {
                startActivity(Intent(this, BookingActivity::class.java))
                finish()
            })
        }
    }
}
