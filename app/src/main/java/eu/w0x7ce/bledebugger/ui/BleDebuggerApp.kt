package eu.w0x7ce.bledebugger.ui

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.w0x7ce.bledebugger.R
import eu.w0x7ce.bledebugger.core.i18n.AppLanguage
import eu.w0x7ce.bledebugger.core.i18n.LanguageManager
import eu.w0x7ce.bledebugger.core.model.MainTab
import eu.w0x7ce.bledebugger.ui.screens.DebugScreen
import eu.w0x7ce.bledebugger.ui.screens.LabScreen
import eu.w0x7ce.bledebugger.ui.screens.ScanScreen
import eu.w0x7ce.bledebugger.ui.screens.ScopeScreen
import eu.w0x7ce.bledebugger.ui.theme.LabColors
import eu.w0x7ce.bledebugger.ui.theme.MonoStyle

@Composable
fun BleDebuggerApp(
    viewModel: BleDebuggerViewModel,
    onRequestRealBleScan: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val baseContext = LocalContext.current
    val (localizedContext, localizedConfig) = remember(baseContext, state.appLanguage) {
        LanguageManager.wrapContext(baseContext, state.appLanguage)
    }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfig
    ) {
        val isLandscapeScope = localizedConfig.orientation == Configuration.ORIENTATION_LANDSCAPE &&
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
                                val (icon, labelRes) = when (tab) {
                                    MainTab.SCAN -> Icons.Default.Radar to R.string.nav_scan
                                    MainTab.DEBUG -> Icons.Default.Terminal to R.string.nav_debug
                                    MainTab.SCOPE -> Icons.AutoMirrored.Filled.ShowChart to R.string.nav_scope
                                    MainTab.LAB -> Icons.Default.Science to R.string.nav_lab
                                }
                                NavigationBarItem(
                                    selected = state.currentTab == tab,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = {
                                        Icon(
                                            icon,
                                            contentDescription = stringResource(labelRes),
                                            modifier = Modifier.size(21.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            stringResource(labelRes),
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

                // Floating Toast Capsule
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

        if (state.showLanguageDialog) {
            LanguagePickerDialog(
                selected = state.appLanguage,
                onSelect = { lang ->
                    viewModel.setAppLanguage(lang)
                    val newCtx = LanguageManager.wrapContext(baseContext, lang).first
                    val label = newCtx.getString(lang.labelRes)
                    viewModel.showToast(newCtx.getString(R.string.toast_lang_updated, label))
                },
                onDismiss = { viewModel.setLanguageDialogVisible(false) }
            )
        }
    }
}

@Composable
private fun LanguagePickerDialog(
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LabColors.Surface,
        shape = RoundedCornerShape(18.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Language, contentDescription = null, tint = LabColors.TxBlue, modifier = Modifier.size(19.dp))
                Text(stringResource(R.string.lang_dialog_title), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = LabColors.TextPrimary)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.lang_dialog_subtitle), fontSize = 11.sp, color = LabColors.TextMuted)
                AppLanguage.entries.forEach { lang ->
                    val isSel = lang == selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSel) LabColors.TxBlue.copy(alpha = 0.14f) else LabColors.Card)
                            .border(0.75.dp, if (isSel) LabColors.TxBlue.copy(alpha = 0.55f) else LabColors.Hairline, RoundedCornerShape(12.dp))
                            .clickable { onSelect(lang) }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isSel) LabColors.TxBlue else LabColors.CardElevated)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    lang.shortBadge,
                                    style = MonoStyle.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = if (isSel) Color.White else LabColors.TextMuted)
                                )
                            }
                            Text(
                                stringResource(lang.labelRes),
                                fontSize = 13.sp,
                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                color = LabColors.TextPrimary
                            )
                        }
                        if (isSel) {
                            Box(
                                modifier = Modifier.size(18.dp).clip(CircleShape).background(LabColors.TxBlue),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close), color = LabColors.TextMuted)
            }
        }
    )
}
