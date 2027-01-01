package eu.w0x7ce.bledeck.ui

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.w0x7ce.bledeck.core.model.MainTab
import eu.w0x7ce.bledeck.ui.screens.DebugScreen
import eu.w0x7ce.bledeck.ui.screens.LabScreen
import eu.w0x7ce.bledeck.ui.screens.ScanScreen
import eu.w0x7ce.bledeck.ui.screens.ScopeScreen
import eu.w0x7ce.bledeck.ui.theme.LabColors
import eu.w0x7ce.bledeck.ui.theme.MonoStyle

@Composable
fun BleDeckApp(
    viewModel: BleDeckViewModel,
    onRequestRealBleScan: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val config = LocalConfiguration.current
    val isLandscapeScope = config.orientation == Configuration.ORIENTATION_LANDSCAPE &&
        state.currentTab == MainTab.SCOPE

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = LabColors.Background,
        bottomBar = {
            if (!isLandscapeScope && !state.scope.isFullscreen) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.5.dp)
                            .background(LabColors.Hairline)
                    )
                    NavigationBar(
                        containerColor = LabColors.NavBackground,
                        tonalElevation = 0.dp
                    ) {
                        MainTab.entries.forEach { tab ->
                            val icon = when (tab) {
                                MainTab.SCAN -> Icons.Default.Radar
                                MainTab.DEBUG -> Icons.Default.Terminal
                                MainTab.SCOPE -> Icons.AutoMirrored.Filled.ShowChart
                                MainTab.LAB -> Icons.Default.Science
                            }
                            NavigationBarItem(
                                selected = state.currentTab == tab,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        icon,
                                        contentDescription = tab.label,
                                        modifier = Modifier.size(21.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        tab.label,
                                        fontSize = 11.sp,
                                        fontWeight = if (state.currentTab == tab) FontWeight.SemiBold else FontWeight.Normal,
                                        letterSpacing = 0.1.sp
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = LabColors.TxBlue,
                                    selectedTextColor = LabColors.TxBlue,
                                    unselectedIconColor = LabColors.TextMuted,
                                    unselectedTextColor = LabColors.TextMuted,
                                    indicatorColor = LabColors.TxBlue.copy(alpha = 0.13f)
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (state.currentTab) {
                MainTab.SCAN -> ScanScreen(
                    state = state,
                    viewModel = viewModel,
                    onRequestRealBleScan = onRequestRealBleScan
                )
                MainTab.DEBUG -> DebugScreen(state, viewModel)
                MainTab.SCOPE -> ScopeScreen(state, viewModel)
                MainTab.LAB -> LabScreen(state, viewModel)
            }

            // Sleek Floating Toast Capsule (Apple Dynamic Island style)
            AnimatedVisibility(
                visible = state.toastMessage != null,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(LabColors.CardElevated.copy(alpha = 0.96f))
                        .border(0.75.dp, LabColors.HairlineStrong, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = state.toastMessage.orEmpty(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = LabColors.TextPrimary,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        "  ✓",
                        style = MonoStyle.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = LabColors.RxGreen
                        )
                    )
                }
            }
        }
    }
}
