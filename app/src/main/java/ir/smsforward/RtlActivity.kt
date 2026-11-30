package ir.smsforward

import android.view.View
import androidx.appcompat.app.AppCompatActivity

/**
 * Base of all screens. The language and the layout direction follow the phone:
 * Persian (right-to-left) on a Persian phone, English (left-to-right) otherwise.
 */
abstract class RtlActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        theme.applyStyle(Palettes.overlay(Prefs(this).palette), true) // user's chosen color theme
        super.onCreate(savedInstanceState)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_LOCALE
    }
}
