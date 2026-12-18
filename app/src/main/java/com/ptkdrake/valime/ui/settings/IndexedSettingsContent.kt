package com.ptkdrake.valime.ui.settings

import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable

/**
 * Records the actual list declarations before any rows are composed. Search order is not display
 * order, and conditional rows and notices change indices, so the search index cannot supply them.
 * Only the small declaration list is eager; row composition remains lazy.
 */
internal class IndexedSettingsContent : LazyListScope {
    private val keys = mutableListOf<Any?>()
    private val declarations = mutableListOf<LazyListScope.() -> Unit>()

    fun indexOf(key: Any?): Int = if (key == null) -1 else keys.indexOf(key)

    fun emit(scope: LazyListScope) {
        declarations.forEach { it(scope) }
    }

    override fun item(
        key: Any?,
        contentType: Any?,
        content: @Composable LazyItemScope.() -> Unit,
    ) {
        keys += key
        declarations += { item(key, contentType, content) }
    }

    override fun items(
        count: Int,
        key: ((Int) -> Any)?,
        contentType: (Int) -> Any?,
        itemContent: @Composable LazyItemScope.(Int) -> Unit,
    ) {
        repeat(count) { keys += key?.invoke(it) }
        declarations += { items(count, key, contentType, itemContent) }
    }

    // Compose 1.8 gave stickyHeader an index parameter; the old overload is a deprecated default
    // that forwards here, so this one override records both. The receiver is explicit because the
    // lambda's own LazyListScope is the one the declaration must land in, not this recorder.
    override fun stickyHeader(
        key: Any?,
        contentType: Any?,
        content: @Composable LazyItemScope.(Int) -> Unit,
    ) {
        keys += key
        declarations += { this.stickyHeader(key, contentType, content) }
    }
}
