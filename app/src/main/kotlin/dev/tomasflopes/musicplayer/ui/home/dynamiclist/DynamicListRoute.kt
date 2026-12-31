package dev.tomasflopes.musicplayer.ui.home.dynamiclist

object DynamicListRoute {
    const val ARG_ID = "id"
    const val PATTERN = "dynamic_list/{$ARG_ID}"

    fun create(listId: String) = "dynamic_list/$listId"
}
