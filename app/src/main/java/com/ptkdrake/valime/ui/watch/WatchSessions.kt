package com.ptkdrake.valime.ui.watch

import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner

/**
 * Keeps the last series' watch session alive after its route closes, so leaving an episode and
 * coming back finds its sources and loaded stream instead of searching for them again. Opening
 * another series replaces it.
 */
internal object WatchSessions : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
    private var animeId: Int? = null

    fun ownerFor(animeId: Int): ViewModelStoreOwner {
        if (this.animeId != animeId) {
            viewModelStore.clear()
            this.animeId = animeId
        }
        return this
    }
}
