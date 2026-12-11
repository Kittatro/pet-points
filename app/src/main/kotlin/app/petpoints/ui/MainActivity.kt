package app.petpoints.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import dagger.hilt.android.AndroidEntryPoint

/**
 * Single activity, everything else is Compose
 *
 * `@AndroidEntryPoint` lets Hilt inject into it, and into the ViewModels its screens ask for
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge() // draw behind the status and navigation bars...
        setContent {
            MaterialTheme { // plain Material for v0.1; the scrapbook theme arrives in commit 18
                Surface(Modifier.fillMaxSize().safeDrawingPadding()) { // ...but keep content out of them
                    PetPointsRoot()
                }
            }
        }
    }
}