package me.mudkip.moememos.data.model

import kotlinx.serialization.Serializable

const val DEFAULT_VIEWER_FONT_PERCENT = 100
const val MIN_VIEWER_FONT_PERCENT = 70
const val MAX_VIEWER_FONT_PERCENT = 250
const val VIEWER_FONT_PERCENT_STEP = 10

@Serializable
data class Settings(
    val usersList: List<UserData> = emptyList(),
    val currentUser: String = "",
    val appLockEnabled: Boolean = false,
    val compactMemoList: Boolean = false,
    val viewerFontPercent: Int = DEFAULT_VIEWER_FONT_PERCENT,
)

fun Settings.withViewerFontPercent(percent: Int): Settings =
    copy(viewerFontPercent = percent.coerceIn(MIN_VIEWER_FONT_PERCENT, MAX_VIEWER_FONT_PERCENT))
