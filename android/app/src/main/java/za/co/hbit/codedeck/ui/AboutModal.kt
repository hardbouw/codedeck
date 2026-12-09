package za.co.hbit.codedeck.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import za.co.hbit.codedeck.R
import za.co.hbit.codedeck.about.AboutPalette
import za.co.hbit.codedeck.about.AboutScreen

/** The full-screen popup that holds the About section shared by all of Hardus's apps. */
@Composable
fun AboutModal(onClose: () -> Unit) {
    val context = LocalContext.current
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        LightSystemBarIcons()
        // The About section is designed on a dark page, its own popups included.
        CodeDeckTheme(dark = true) {
            Column(
                Modifier.fillMaxSize().background(AboutPalette.background).safeDrawingPadding(),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.about),
                        Modifier.weight(1f),
                        color = AboutPalette.text,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    IconButton(onClick = onClose) {
                        Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close), tint = AboutPalette.text)
                    }
                }
                Box(Modifier.weight(1f)) {
                    AboutScreen(onMessage = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() })
                }
            }
        }
    }
}
