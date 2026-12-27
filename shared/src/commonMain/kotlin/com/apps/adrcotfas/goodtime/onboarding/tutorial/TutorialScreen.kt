/**
 *     Goodtime Productivity
 *     Copyright (C) Adrian Cotfas
 *
 *     This program is free software: you can redistribute it and/or modify
 *     it under the terms of the GNU General Public License as published by
 *     the Free Software Foundation, either version 3 of the License, or
 *     (at your option) any later version.
 *
 *     This program is distributed in the hope that it will be useful,
 *     but WITHOUT ANY WARRANTY; without even the implied warranty of
 *     MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *     GNU General Public License for more details.
 *
 *     You should have received a copy of the GNU General Public License
 *     along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.apps.adrcotfas.goodtime.onboarding.tutorial

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Mouse
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.ui.graphics.vector.ImageVector
import com.apps.adrcotfas.goodtime.onboarding.DesktopTutorialIllustration
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.apps.adrcotfas.goodtime.onboarding.PageIndicator
import goodtime_productivity.shared.generated.resources.Res
import goodtime_productivity.shared.generated.resources.windows_tutorial_click
import goodtime_productivity.shared.generated.resources.windows_tutorial_horizontal
import goodtime_productivity.shared.generated.resources.windows_tutorial_vertical
import goodtime_productivity.shared.generated.resources.windows_tutorial_keys
import goodtime_productivity.shared.generated.resources.windows_tutorial_title
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

data class TutorialScreenData(
    val title: StringResource,
    val icon: ImageVector,
    val sample: String,
) {
    companion object {
        val pages =
            listOf(
                TutorialScreenData(
                    title = Res.string.windows_tutorial_click,
                    icon = Icons.Outlined.Mouse,
                    sample = "25:00",
                ),
                TutorialScreenData(
                    title = Res.string.windows_tutorial_horizontal,
                    icon = Icons.Outlined.SwapHoriz,
                    sample = "05:00",
                ),
                TutorialScreenData(
                    title = Res.string.windows_tutorial_vertical,
                    icon = Icons.Outlined.SwapVert,
                    sample = "+1 min",
                ),
                TutorialScreenData(
                    title = Res.string.windows_tutorial_keys,
                    icon = Icons.Outlined.Keyboard,
                    sample = "F11  /  Esc",
                ),
            )
    }
}

@Composable
fun TutorialScreen(
    modifier: Modifier = Modifier,
    onClose: () -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    val pages = TutorialScreenData.pages
    val pagerState = rememberPagerState(pageCount = { pages.size })

    val black = Color.Black

    Box(
        modifier =
        Modifier
            .fillMaxSize()
            .background(black.copy(alpha = 0.68f))
            .then(modifier),
    ) {
        Column(
            modifier =
            Modifier
                .fillMaxSize()
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(64.dp, Alignment.CenterVertically),
        ) {
            HorizontalPager(state = pagerState) { page ->
                TutorialPage(
                    title = stringResource(pages[page].title),
                    icon = pages[page].icon,
                    sample = pages[page].sample,
                )
            }
        }

        val isLastPage = pagerState.currentPage == pages.lastIndex

        FloatingActionButton(
            modifier =
            Modifier
                .align(Alignment.BottomEnd)
                .padding(32.dp)
                .size(72.dp),
            elevation = FloatingActionButtonDefaults.bottomAppBarFabElevation(),
            shape = CircleShape,
            onClick = {
                if (isLastPage) {
                    onClose()
                } else {
                    coroutineScope.launch {
                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                    }
                }
            },
        ) {
            Crossfade(isLastPage, label = "onboarding button") {
                if (it) {
                    Icon(Icons.Filled.Check, contentDescription = "Finish")
                } else {
                    Icon(
                        Icons.AutoMirrored.Default.ArrowForward,
                        contentDescription = "Finish",
                    )
                }
            }
        }

        PageIndicator(
            modifier =
            Modifier
                .align(Alignment.BottomCenter)
                .padding(32.dp),
            pageCount = pages.size,
            currentPage = pagerState.currentPage,
            color = Color.White.copy(alpha = 0.4f),
            selectionColor = Color.White,
        )

        IconButton(
            modifier = Modifier.align(Alignment.TopEnd).padding(end = 16.dp),
            onClick = {
                onClose()
            },
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = null,
                tint = Color.White,
            )
        }
    }
}

@Composable
private fun TutorialPage(title: String, icon: ImageVector, sample: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        DesktopTutorialIllustration(icon, sample)
        Text(
            text = stringResource(Res.string.windows_tutorial_title),
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
        )
        Text(
            text = title,
            modifier = Modifier.fillMaxWidth(0.85f),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = Color.White,
        )
    }
}
