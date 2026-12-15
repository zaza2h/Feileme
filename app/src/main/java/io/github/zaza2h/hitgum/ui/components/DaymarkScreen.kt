package io.github.zaza2h.hitgum.ui.components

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.zaza2h.hitgum.R

// Material 3 compact-to-medium width breakpoint.
internal const val MediumWindowWidthDp = 600

// The app bars require this opt-in on the project's Compose BOM.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DaymarkScreen(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    prominentTitle: Boolean = false,
    itemSpacing: Dp = 24.dp,
    bottomPadding: Dp = 32.dp,
    content: LazyListScope.() -> Unit
) {
    val margin = if (LocalConfiguration.current.screenWidthDp < MediumWindowWidthDp) 16.dp else 24.dp

    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            val barModifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()
            val colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            if (prominentTitle) {
                MediumTopAppBar(
                    modifier = barModifier,
                    expandedHeight = 96.dp,
                    title = {
                        Text(title, Modifier.padding(start = margin).semantics { heading() })
                    },
                    colors = colors
                )
            } else {
                TopAppBar(
                    modifier = barModifier,
                    title = {
                        Text(
                            title,
                            modifier = Modifier
                                .padding(start = if (onBack == null) margin - 16.dp else 0.dp)
                                .semantics { heading() }
                        )
                    },
                    navigationIcon = {
                        if (onBack != null) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back))
                            }
                        }
                    },
                    colors = colors
                )
            }
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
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
