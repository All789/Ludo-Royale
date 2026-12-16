package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.data.local.LudoPreferences
import com.example.domain.ludo.AiDifficulty
import com.example.domain.ludo.LudoColor
import com.example.domain.ludo.PlayerConfig
import com.example.domain.ludo.PlayerType
import com.example.ui.components.AdMobBannerBar
import com.example.ui.components.AdMobExitDialogAd
import com.example.ui.components.LudoSoundPlayer
import com.example.ui.components.RulesSheet
import com.example.ui.components.SoundVolumeControlCard
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.LudoBlue
import com.example.ui.theme.LudoGreen
import com.example.ui.theme.LudoRed
import com.example.ui.theme.TabletopCard
import com.example.ui.theme.TabletopElevated
import com.example.ui.theme.TabletopMidnight
import com.example.ui.theme.TabletopNavy
import com.example.viewmodel.HomeViewModel
import com.example.viewmodel.UiState

@Composable
fun HomeScreen(
    homeViewModel: HomeViewModel,
    isAuthenticated: Boolean,
    fallbackUserName: String,
    backExitEnabled: Boolean = true,
    showBannerAd: Boolean = true,
    onStartLocalMatch: (List<PlayerConfig>) -> Unit,
    onOpenOnlineLobby: () -> Unit,
    onOpenSupport: (Int) -> Unit,
    onSignInClick: () -> Unit,
    onSignOut: () -> Unit,
    onExitApp: () -> Unit
) {
    val context = LocalContext.current
    val websiteUrl = stringResource(R.string.developer_website_url)
    val developerName = stringResource(R.string.developer_name)
    val developerCountry = stringResource(R.string.developer_country)
    val profileState by homeViewModel.userProfile.collectAsStateWithLifecycle()
    val guestStats by homeViewModel.guestStats.collectAsStateWithLifecycle()
    val preferences by homeViewModel.preferences.collectAsStateWithLifecycle()
    val onlinePlayers by homeViewModel.onlinePlayers.collectAsStateWithLifecycle()

    var showSetupSheet by remember { mutableStateOf<Boolean?>(null) } // true = vs AI, false = Pass & Play
    var showRules by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }

    BackHandler(
        enabled = backExitEnabled && !showRules && !showSettings && showSetupSheet == null && !showExitDialog
    ) {
        showExitDialog = true
    }

    val profile = (profileState as? UiState.Success)?.data
    val displayName = if (isAuthenticated) {
        profile?.displayName?.ifBlank { fallbackUserName } ?: fallbackUserName
    } else {
        "Player 1"
    }
    val winsCount = if (isAuthenticated) (profile?.wins ?: 0L) else guestStats.wins
    val matchesCount = if (isAuthenticated) (profile?.gamesPlayed ?: 0L) else guestStats.gamesPlayed
    val capturesCount = if (isAuthenticated) (profile?.captures ?: 0L) else guestStats.captures

    Scaffold(
        containerColor = TabletopMidnight,
        bottomBar = {
            if (showBannerAd) {
                AdMobBannerBar()
            }
        },
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(TabletopNavy, TabletopMidnight)
                    )
                )
                .padding(innerPadding)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_arena_bg),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.28f,
                modifier = Modifier.fillMaxSize()
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                // Top Header Bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "LUDO ROYALE",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = GoldBright
                        )
                        Text(
                            text = if (isAuthenticated) "Welcome, $displayName" else "Guest Mode • Offline Play Ready",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { showRules = true },
                        modifier = Modifier.testTag("home_rules_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                            contentDescription = stringResource(R.string.rules_button_cd),
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = { showSettings = true },
                        modifier = Modifier.testTag("home_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = stringResource(R.string.settings_button_cd),
                            tint = Color.White
                        )
                    }
                    if (isAuthenticated) {
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = stringResource(R.string.sign_out_cd),
                                tint = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    } else {
                        TextButton(
                            onClick = onSignInClick,
                            modifier = Modifier.testTag("sign_in_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Login,
                                contentDescription = stringResource(R.string.sign_in_cd),
                                tint = GoldBright,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Sign In",
                                color = GoldBright,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    IconButton(
                        onClick = { showExitDialog = true },
                        modifier = Modifier.testTag("home_exit_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = stringResource(R.string.exit_app_cd),
                            tint = Color.White.copy(alpha = 0.78f)
                        )
                    }
                }

                // Hero Quick-Play Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .border(1.5.dp, GoldPrimary.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_ludo_hero),
                        contentDescription = "Ludo Royale arena banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        TabletopMidnight.copy(alpha = 0.92f),
                                        TabletopMidnight.copy(alpha = 0.45f)
                                    )
                                )
                            )
                    )
                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp)
                    ) {
                        Column {
                            Text(
                                text = "Quick Duel",
                                style = MaterialTheme.typography.labelLarge,
                                color = GoldBright
                            )
                            Text(
                                text = "Jump Straight Into Action",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        Button(
                            onClick = {
                                val duelColors = com.example.domain.ludo.LudoEngine.colorsForPlayerCount(2)
                                onStartLocalMatch(
                                    listOf(
                                        PlayerConfig(duelColors[0], displayName, PlayerType.HUMAN),
                                        PlayerConfig(duelColors[1], "Bot Vega", PlayerType.AI, aiDifficulty = AiDifficulty.TACTICAL)
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GoldPrimary,
                                contentColor = TabletopMidnight
                            ),
                            modifier = Modifier.testTag("quick_duel_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("1v1 vs Tactical Bot", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Career Stats Strip
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StatTile(
                        icon = Icons.Default.EmojiEvents,
                        tint = GoldBright,
                        label = "Wins",
                        value = winsCount.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        icon = Icons.Default.Groups,
                        tint = LudoGreen,
                        label = "Matches",
                        value = matchesCount.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        icon = Icons.Default.FlashOn,
                        tint = LudoRed,
                        label = "Captures",
                        value = capturesCount.toString(),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Game Mode Cards
                Text(
                    text = "Choose Game Mode",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )

                ModeActionCard(
                    title = "Play vs AI",
                    subtitle = "2 to 4 players with Casual or Tactical bots",
                    icon = Icons.Default.SmartToy,
                    accent = GoldPrimary,
                    onClick = { showSetupSheet = true },
                    modifier = Modifier.testTag("mode_vs_ai_card")
                )

                ModeActionCard(
                    title = "Pass & Play",
                    subtitle = "Local tabletop multiplayer with friends on one device",
                    icon = Icons.Default.Groups,
                    accent = LudoGreen,
                    onClick = { showSetupSheet = false },
                    modifier = Modifier.testTag("mode_pass_play_card")
                )

                ModeActionCard(
                    title = "Online Multiplayer",
                    subtitle = if (isAuthenticated) {
                        "${onlinePlayers.size} online now • Send match requests or join live tables"
                    } else {
                        "Sign in with Google to host or join live online rooms"
                    },
                    icon = Icons.Default.Public,
                    accent = LudoBlue,
                    onClick = onOpenOnlineLobby,
                    modifier = Modifier.testTag("mode_online_card")
                )

                // Support, Developer Website & Privacy Policy Strip
                Surface(
                    color = TabletopCard,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Text(
                            text = "Support, Website & Privacy",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                        Text(
                            text = "Developer: $developerName • $developerCountry",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = { onOpenSupport(0) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_contact_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Email,
                                    contentDescription = null,
                                    tint = GoldBright,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Contact", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onOpenSupport(1) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_privacy_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PrivacyTip,
                                    contentDescription = null,
                                    tint = LudoBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Policy", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { openExternalUrl(context, websiteUrl) { } },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_website_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Language,
                                    contentDescription = null,
                                    tint = LudoGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Site", maxLines = 1)
                            }
                        }
                        Text(
                            text = stringResource(
                                R.string.app_version_format,
                                BuildConfig.VERSION_NAME,
                                BuildConfig.VERSION_CODE
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            modifier = Modifier.testTag("home_app_version_label")
                        )
                    }
                }
            }
        }
    }

    if (showSetupSheet != null) {
        LocalMatchSetupSheet(
            defaultPlayerName = displayName,
            defaultVsAi = showSetupSheet == true,
            onDismiss = { showSetupSheet = null },
            onStartMatch = { configs ->
                showSetupSheet = null
                onStartLocalMatch(configs)
            }
        )
    }

    if (showRules) {
        RulesSheet(onDismiss = { showRules = false })
    }

    if (showSettings) {
        SettingsBottomSheet(
            preferences = preferences,
            onHapticsChange = homeViewModel::setHapticsEnabled,
            onSoundChange = homeViewModel::setSoundEffectsEnabled,
            onSoundVolumeChange = homeViewModel::setSoundVolume,
            onAutoMoveChange = homeViewModel::setAutoMoveSingleChoice,
            onOpenContact = {
                showSettings = false
                onOpenSupport(0)
            },
            onOpenPrivacy = {
                showSettings = false
                onOpenSupport(1)
            },
            onOpenWebsite = {
                showSettings = false
                openExternalUrl(context, websiteUrl) { }
            },
            onDismiss = { showSettings = false }
        )
    }

    if (showExitDialog) {
        ExitConfirmationDialog(
            onStay = { showExitDialog = false },
            onConfirmExit = {
                showExitDialog = false
                onExitApp()
            }
        )
    }
}

@Composable
private fun ExitConfirmationDialog(
    onStay: () -> Unit,
    onConfirmExit: () -> Unit
) {
    Dialog(
        onDismissRequest = onStay,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = TabletopElevated,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .widthIn(max = 390.dp)
                .fillMaxWidth()
                .border(1.5.dp, GoldPrimary.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                .testTag("exit_confirmation_dialog")
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(GoldPrimary.copy(alpha = 0.16f))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = null,
                        tint = GoldBright,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = stringResource(R.string.exit_dialog_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.exit_dialog_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                AdMobExitDialogAd()

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onConfirmExit,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFFB4AB)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("exit_dialog_confirm_button")
                    ) {
                        Text(
                            text = stringResource(R.string.exit_dialog_confirm),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                    Button(
                        onClick = onStay,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GoldPrimary,
                            contentColor = TabletopMidnight
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("exit_dialog_stay_button")
                    ) {
                        Text(
                            text = stringResource(R.string.exit_dialog_stay),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    icon: ImageVector,
    tint: Color,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = TabletopCard,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ModeActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = TabletopElevated,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(16.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "Open $title",
                tint = accent
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsBottomSheet(
    preferences: LudoPreferences,
    onHapticsChange: (Boolean) -> Unit,
    onSoundChange: (Boolean) -> Unit,
    onSoundVolumeChange: (Float) -> Unit,
    onAutoMoveChange: (Boolean) -> Unit,
    onOpenContact: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenWebsite: () -> Unit,
    onDismiss: () -> Unit
) {
    val previewPlayer = remember { LudoSoundPlayer() }
    DisposableEffect(Unit) {
        onDispose { previewPlayer.release() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = TabletopNavy
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .navigationBarsPadding()
        ) {
            Text(
                text = "Match Preferences",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            SettingToggleRow(
                title = "Tactile Haptics",
                subtitle = "Vibrate subtly on dice rolls and pawn actions",
                checked = preferences.hapticsEnabled,
                onCheckedChange = onHapticsChange
            )
            SettingToggleRow(
                title = "Sound Effects",
                subtitle = "Play crisp board clicks, captures, and win chimes",
                checked = preferences.soundEffectsEnabled,
                onCheckedChange = onSoundChange
            )
            SoundVolumeControlCard(
                soundEnabled = preferences.soundEffectsEnabled,
                volume = preferences.soundVolume,
                onVolumeChange = onSoundVolumeChange,
                onPreviewSound = { vol -> previewPlayer.playDiceRoll(true, vol) }
            )
            SettingToggleRow(
                title = "Auto-Move Single Option",
                subtitle = "Automatically move when only one distinct choice is legal",
                checked = preferences.autoMoveSingleChoice,
                onCheckedChange = onAutoMoveChange
            )

            HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

            Text(
                text = "About & Support",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = GoldBright
            )
            Text(
                text = "${stringResource(R.string.developer_name)} • ${stringResource(R.string.developer_country)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(
                    R.string.app_version_format,
                    BuildConfig.VERSION_NAME,
                    BuildConfig.VERSION_CODE
                ),
                style = MaterialTheme.typography.labelMedium,
                color = GoldBright,
                modifier = Modifier.testTag("settings_app_version_label")
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onOpenContact,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Contact Us", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenPrivacy,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Privacy Policy", maxLines = 1)
                }
            }
            OutlinedButton(
                onClick = onOpenWebsite,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Visit Developer Website")
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        color = TabletopCard,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
