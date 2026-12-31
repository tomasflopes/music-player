package dev.tomasflopes.musicplayer.radio

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

fun interface ShortMessages {
    fun show(text: String)
}

@Singleton
class ToastMessages
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) : ShortMessages {
        private val main = Handler(Looper.getMainLooper())

        override fun show(text: String) {
            main.post { Toast.makeText(context, text, Toast.LENGTH_SHORT).show() }
        }
    }
