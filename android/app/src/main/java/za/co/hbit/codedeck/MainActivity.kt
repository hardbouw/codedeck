package za.co.hbit.codedeck

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import za.co.hbit.codedeck.ui.CodeDeckRoot
import za.co.hbit.codedeck.ui.CodeDeckTheme
import za.co.hbit.codedeck.ui.MainViewModel

/** AppCompatActivity, so the per-app language choice works on every Android version. */
class MainActivity : AppCompatActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The camera screen is dark, so the system icons are light in both themes.
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        setContent { CodeDeckTheme { CodeDeckRoot(viewModel) } }
    }
}
