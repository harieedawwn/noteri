package vn.noteri.nav.home

import kotlin.math.abs

/** Pager position as a float (page + offset fraction), clamped to the tab range. */
internal fun pagerPosition(page: Int, offsetFraction: Float, tabCount: Int): Float =
    (page + offsetFraction).coerceIn(0f, (tabCount - 1).toFloat())

/** 1 when [tab] is exactly under the capsule, 0 when a full tab away or more. */
internal fun tabProximity(position: Float, tab: Int): Float = (1f - abs(position - tab)).coerceIn(0f, 1f)
