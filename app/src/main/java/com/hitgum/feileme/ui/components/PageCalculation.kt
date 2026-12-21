package com.hitgum.feileme.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Keep the result in the caller's Lazy across pager disposal. Never wait on a
// worker's unfinished large calculation from the UI thread.
@Composable
internal fun <T : Any> Lazy<T>.pageValue(recordCount: Int): T? {
    if (recordCount < 256 || isInitialized()) return value
    val result = remember(this) { mutableStateOf<T?>(null) }
    LaunchedEffect(this) {
        result.value = withContext(Dispatchers.Default) { value }
    }
    return result.value
}
