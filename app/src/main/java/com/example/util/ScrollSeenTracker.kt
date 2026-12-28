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

            // Solo se marca leído lo que ya salió por la parte superior de la
            // pantalla: los índices anteriores al primero visible. Un artículo
            // que aparece por abajo, o que sigue visible al parar el scroll,
            // no se marca, para poder leer su título sin que se ponga gris.
            val seen = LinkedHashSet<Int>()
            if (prevFirst != null && firstVisibleIndex > prevFirst) {
                for (i in prevFirst until firstVisibleIndex) {
                    if (i in 0 until totalItemsCount) {
                        seen.add(i)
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

            // Igual que en la lista: solo se marca la página que ya salió de
            // pantalla, nunca la que acaba de aparecer.
            val result = if (safeCurrent > prev) {
                val delta = safeCurrent - prev
                if (delta <= 2) {
                    (prev until safeCurrent).toList()
                } else {
                    // Salto grande: no se marcan las páginas saltadas ni la de destino.
                    emptyList()
                }
            } else {
                emptyList()
            }

            lastSettledPage = safeCurrent
            return result
        }
    }
}
