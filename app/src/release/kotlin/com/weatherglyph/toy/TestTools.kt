package com.weatherglyph.toy

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.weatherglyph.toy.ui.Actions
import com.weatherglyph.toy.ui.AppState

// Release builds have no test tools: these only keep the shared code compiling.

@Composable
@Suppress("UNUSED_PARAMETER")
fun TestToolsScreen(state: AppState, store: ToyStore, onLiveChanged: (Boolean) -> Unit, actions: Actions) = Unit

@Suppress("UNUSED_PARAMETER")
internal fun Modifier.testToolsPress(open: (() -> Unit)?): Modifier = this
