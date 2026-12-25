package com.hitgum.feileme.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hitgum.feileme.R

// Material 3 compact-to-medium width breakpoint.
internal const val MediumWindowWidthDp = 600

internal val LocalTabListState = compositionLocalOf<LazyListState?> { null }

// The app bars require this opt-in on the project's Compose BOM.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FeilemeScreen(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    itemSpacing: Dp = 24.dp,
    bottomPadding: Dp = 32.dp,
    actions: @Composable () -> Unit = {},
    content: LazyListScope.() -> Unit
) {
    val margin = if (LocalConfiguration.current.screenWidthDp < MediumWindowWidthDp) 16.dp else 24.dp

    val listState = LocalTabListState.current ?: rememberLazyListState()
    val colors = MaterialTheme.colorScheme
    val barColor by animateColorAsState(
        targetValue = if (colors.surface != Color.Black && listState.canScrollBackward) colors.surfaceContainer else colors.surface,
        animationSpec = tween(180),
        label = "Scrolled app bar"
    )

    Column(modifier.fillMaxSize().background(colors.surface)) {
        // Tint the entire bar, including the status inset and wide-screen margins.
        Box(Modifier.fillMaxWidth().background(barColor), contentAlignment = Alignment.TopCenter) {
            TopAppBar(
                modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                title = {
                    Text(
                        title,
                        modifier = Modifier
                            .padding(start = if (onBack == null) margin - 16.dp else 0.dp)
                            .semantics { heading() }
                    )
                },
                actions = { actions() },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                state = listState,
                modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = margin,
                    top = 8.dp,
                    end = margin,
                    bottom = bottomPadding
                ),
                verticalArrangement = Arrangement.spacedBy(itemSpacing),
                content = content
            )
        }
    }
}

@Composable
internal fun SectionHeading(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.semantics { heading() },
        style = MaterialTheme.typography.titleMedium
    )
}
