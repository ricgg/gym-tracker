package app.gymtracker.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.gymtracker.GymApp
import app.gymtracker.ui.*

/** The widget's number, typed: a small window over the home screen with the keyboard already up. */
class QuickWeightActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as GymApp
        setContent {
            CompositionLocalProvider(LocalApp provides app) {
                GymColors(isDark(app.store.prefs.collectAsState().value.dark)) {
                    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer) {
                        WeightEntry(Modifier.fillMaxWidth().padding(20.dp), typing = true) { finish() }
                    }
                }
            }
        }
    }
}
