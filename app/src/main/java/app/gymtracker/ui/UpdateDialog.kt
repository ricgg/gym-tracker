package app.gymtracker.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.gymtracker.BuildConfig
import app.gymtracker.domain.t
import app.gymtracker.update.UpdateState

/** Offers a new version, to install now or put off. One found on its own waits for the workout to end. */
@Composable
fun UpdateDialog(training: Boolean) {
    val updates = LocalApp.current.updates
    val state by updates.state.collectAsStateWithLifecycle()
    when (val now = state) {
        is UpdateState.Available -> if (now.asked || !training) AlertDialog(
            onDismissRequest = updates::close,
            title = { Text(t("Hay una versión nueva: ${now.release.version}", "New version: ${now.release.version}")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (now.failed) Text(t("No se ha podido instalar. Revisa la conexión; en un Samsung, también que el Bloqueador automático esté apagado.", "It couldn't be installed. Check the connection and, on a Samsung, that Auto Blocker is off."), color = MaterialTheme.colorScheme.error)
                    if (now.release.notes.isNotEmpty()) Text(now.release.notes)
                    Muted(t("Tienes la ${BuildConfig.VERSION_NAME}. Tus datos se conservan.", "You have ${BuildConfig.VERSION_NAME}. Your data is kept."))
                }
            },
            confirmButton = { Button({ updates.install(now.release) }, shape = MaterialTheme.shapes.small) { Text(t("Actualizar", "Update")) } },
            dismissButton = { TextButton({ updates.postpone(now.release) }) { Text(t("Posponer", "Later")) } },
        )
        is UpdateState.Downloading -> AlertDialog(
            onDismissRequest = {},
            title = { Text(t("Descargando la ${now.release.version}", "Downloading ${now.release.version}")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LinearProgressIndicator({ now.share }, Modifier.fillMaxWidth())
                    Muted(t("Después Android te pedirá permiso para instalarla.", "Android will then ask you to allow the installation."))
                }
            },
            confirmButton = {},
        )
        else -> {}
    }
}
