package com.example.util

import com.example.data.remote.WebDavService

data class VisibleItemWindow(
    val index: Int,
    val offset: Int,
    val size: Int
)

object ScrollSeenRules {
    private val NON_SCROLL_MARKABLE_GROUPS = setOf(
        "favoritos",
        "guardar",
        "resumenes",
        "resumen",
        "relevantes",
        "tts",
        "local_storage"
    )

    private const val MAX_CONTINUOUS_SCROLL_DELTA = 3
    private const val TOP_START_OFFSET_THRESHOLD_PX = 48
    private const val MIN_VISIBLE_FRACTION = 0.55f

    fun isEligibleGroup(groupId: String?): Boolean {
        if (groupId.isNullOrBlank()) return false
        val norm = WebDavService.normalizeGroupId(groupId)
        return norm.isNotBlank() && norm !in NON_SCROLL_MARKABLE_GROUPS
    }

    /**
     * Stateful tracker for LazyColumn timeline scroll.
     * Prevents false-positive "seen" marks on initial render, group switches,
     * tiny accidental nudges at index 0, upward scrolling, and large jumps.
     */
    class TimelineTracker {
        private var previousFirstVisibleIndex: Int? = null
        private var hasGenuineScrollStarted = false

        fun reset() {
            previousFirstVisibleIndex = null
            hasGenuineScrollStarted = false
        }

        fun evaluate(
            groupId: String?,
            isSelectionMode: Boolean,
            firstVisibleIndex: Int,
            firstVisibleOffset: Int,
            visibleItems: List<VisibleItemWindow>,
            viewportStart: Int,
            viewportEnd: Int,
            isScrollInProgress: Boolean,
            totalItemsCount: Int
        ): List<Int> {
            if (isSelectionMode || !isEligibleGroup(groupId) || totalItemsCount <= 0 || visibleItems.isEmpty()) {
                return emptyList()
            }

            if (!hasGenuineScrollStarted) {
                val movedFromRestAtTop = isScrollInProgress ||
                    (firstVisibleIndex == 0 && firstVisibleOffset > TOP_START_OFFSET_THRESHOLD_PX)
                if (!movedFromRestAtTop) {
                    // Ignore stale indices lingering from a previous group before scrollToItem(0) runs.
                    return emptyList()
                }
                hasGenuineScrollStarted = true
                previousFirstVisibleIndex = firstVisibleIndex
            }

            val prevFirst = previousFirstVisibleIndex
            if (prevFirst != null) {
                val delta = firstVisibleIndex - prevFirst
                if (delta > MAX_CONTINUOUS_SCROLL_DELTA) {
                    // Large programmatic or scrollbar jump: do not mark skipped articles as read.
                    previousFirstVisibleIndex = firstVisibleIndex
                    return emptyList()
                }
                if (delta < 0) {
                    // Scrolling upward / returning to previous items: do not mark unread items as newly seen.
                    previousFirstVisibleIndex = firstVisibleIndex
                    return emptyList()
                }
            }

            val atTopRest = firstVisibleIndex == 0 && firstVisibleOffset <= TOP_START_OFFSET_THRESHOLD_PX
            if (atTopRest) {
                previousFirstVisibleIndex = firstVisibleIndex
                return emptyList()
            }

            val seen = LinkedHashSet<Int>()

            // Mark only the bounded items that continuously scrolled past the top of the viewport.
            if (prevFirst != null && firstVisibleIndex > prevFirst) {
                for (i in prevFirst until firstVisibleIndex) {
                    if (i in 0 until totalItemsCount) {
                        seen.add(i)
                    }
                }
            }

            // When scroll settles, mark items substantially visible in the viewport.
            if (!isScrollInProgress) {
                val viewportHeight = (viewportEnd - viewportStart).coerceAtLeast(1)
                for (item in visibleItems) {
                    if (item.index !in 0 until totalItemsCount || item.size <= 0) continue
                    val itemStart = maxOf(item.offset, viewportStart)
                    val itemEnd = minOf(item.offset + item.size, viewportEnd)
                    val visiblePx = (itemEnd - itemStart).coerceAtLeast(0)
                    val itemFraction = visiblePx.toFloat() / item.size.toFloat()
                    val viewportFraction = visiblePx.toFloat() / viewportHeight.toFloat()
                    if (itemFraction >= MIN_VISIBLE_FRACTION || viewportFraction >= 0.45f) {
                        seen.add(item.index)
                    }
                }
            }

            previousFirstVisibleIndex = firstVisibleIndex
            return seen.sorted()
        }
    }

    /**
     * Stateful tracker for HorizontalPager carousel.
     * Never marks pages while a drag is still in progress or snapped back to the same page.
     */
    class CarouselTracker {
        private var lastSettledPage: Int = 0

        fun reset(initialPage: Int = 0) {
            lastSettledPage = initialPage.coerceAtLeast(0)
        }

        fun evaluate(
            groupId: String?,
            isSelectionMode: Boolean,
            currentPage: Int,
            isScrollInProgress: Boolean,
            totalItemsCount: Int
        ): List<Int> {
            if (isSelectionMode || !isEligibleGroup(groupId) || totalItemsCount <= 0) {
                return emptyList()
            }
            if (isScrollInProgress) {
                return emptyList()
            }

            val safeCurrent = currentPage.coerceIn(0, totalItemsCount - 1)
            val prev = lastSettledPage.coerceIn(0, totalItemsCount - 1)
            if (safeCurrent == prev) {
                return emptyList()
            }

            val result = if (safeCurrent > prev) {
                val delta = safeCurrent - prev
                if (delta <= 2) {
                    (prev..safeCurrent).toList()
                } else {
                    // Large jump: only mark the destination slide, not skipped intermediate slides.
                    listOf(safeCurrent)
                }
            } else {
                emptyList()
            }

            lastSettledPage = safeCurrent
            return result
        }
    }
}
