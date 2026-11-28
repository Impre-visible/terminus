package dev.chevrier.terminus.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {
    private val store by lazy { AppStore(applicationContext) }
    private val tipJar by lazy { TipJar(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Notifier.createChannel(this)
        setContent {
            TerminusTheme {
                TerminusApp(store, tipJar)
            }
        }
    }
}
