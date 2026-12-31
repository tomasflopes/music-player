package dev.tomasflopes.musicplayer.ui.settings.review

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.sync.DeleteBlock
import dev.tomasflopes.musicplayer.core.sync.DeleteResult
import dev.tomasflopes.musicplayer.core.sync.ReviewItem
import dev.tomasflopes.musicplayer.core.sync.WriteAccess

private const val WAIT = "Wait for the sync to finish."
private const val NO_ACCESS = "Allow the app to write to your music folder in Library sync."

/** [song] is null for a file the library does not list. */
data class ReviewRow(
    val path: String,
    val title: String,
    val song: Song?,
)

/** A question before an action on [paths]. */
data class ReviewDialog(
    val title: String?,
    val text: String,
    val button: String,
    val delete: Boolean = false,
    val paths: List<String> = emptyList(),
)

data class ReviewUiState(
    val pending: List<ReviewRow>,
    val kept: List<ReviewRow>,
    val canAct: Boolean,
    val canDelete: Boolean,
    val deleting: Boolean,
    /** Why actions are off. */
    val reason: String?,
    val dialog: ReviewDialog? = null,
    val notice: String? = null,
) {
    /** The row on the Library sync screen; null hides it. */
    val rowValue: String?
        get() =
            listOfNotNull(
                pending.size.takeIf { it > 0 }?.let { "$it to review" },
                kept.size.takeIf { it > 0 }?.let { "$it kept" },
            ).joinToString().ifEmpty { null }
}

@Suppress("LongParameterList")
fun reviewUi(
    items: List<ReviewItem>,
    songs: List<Song>,
    rootPath: String?,
    running: Boolean,
    access: WriteAccess?,
    deleting: Boolean,
): ReviewUiState {
    val byPath = songs.associateBy { it.path }

    fun row(item: ReviewItem): ReviewRow {
        val song = rootPath?.let { byPath[it + item.path] }
        return ReviewRow(item.path, song?.title ?: item.path.substringAfterLast('/'), song)
    }
    val (kept, pending) = items.partition { it.kept }
    val canAct = !running && !deleting
    return ReviewUiState(
        pending = pending.map(::row),
        kept = kept.map(::row),
        canAct = canAct,
        canDelete = canAct && access == WriteAccess.Ready,
        deleting = deleting,
        reason =
            when {
                running -> WAIT
                access != null && access != WriteAccess.Ready -> NO_ACCESS
                else -> null
            },
    )
}

fun deleteDialog(rows: List<ReviewRow>): ReviewDialog {
    val one = rows.size == 1
    return ReviewDialog(
        title =
            if (one) {
                "Delete \"${rows.first().title}\" from this phone?"
            } else {
                "Delete ${rows.size} songs from this phone?"
            },
        text =
            if (one) {
                "It isn't on the server, so this may be the only copy. This can't be undone. " +
                    "Its plays stay in your stats."
            } else {
                "They aren't on the server, so these may be the only copies. This can't be undone. " +
                    "Their plays stay in your stats."
            },
        button = "Delete",
        delete = true,
        paths = rows.map { it.path },
    )
}

fun keepAllDialog(
    count: Int,
    paths: List<String> = emptyList(),
) = ReviewDialog(
    null,
    "Keep ${if (count == 1) "1 song" else "all $count songs"}? You can undo this below.",
    "Keep",
    paths = paths,
)

/** Null when there is nothing to say. */
fun deletedNotice(result: DeleteResult): String? =
    when (result.blocked) {
        DeleteBlock.SYNC_RUNNING -> WAIT
        DeleteBlock.NO_WRITE_ACCESS -> NO_ACCESS
        DeleteBlock.OTHER_FOLDER -> "Sync this music folder first."
        null ->
            listOfNotNull(
                result.deleted.takeIf { it > 0 }?.let { "Deleted $it ${if (it == 1) "song" else "songs"}." },
                result.failed.takeIf { it > 0 }?.let { "$it couldn't be deleted." },
                result.onServer.takeIf { it > 0 }?.let {
                    if (it == 1) {
                        "1 is on the server now, so it was kept."
                    } else {
                        "$it are on the server now, so they were kept."
                    }
                },
            ).joinToString(" ").ifEmpty { null }
    }
