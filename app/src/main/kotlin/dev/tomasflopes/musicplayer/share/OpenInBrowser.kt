package dev.tomasflopes.musicplayer.share

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.net.toUri

internal const val ADD_PAGE_NOT_SET = "Set the Add music page in Library sync first"
private const val NO_BROWSER = "No browser on this phone"

fun openInBrowser(
    context: Context,
    url: String,
) {
    val view =
        Intent(Intent.ACTION_VIEW, url.toUri())
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(view)
    } catch (ignored: ActivityNotFoundException) {
        Toast.makeText(context, NO_BROWSER, Toast.LENGTH_SHORT).show()
    }
}
