package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Patterns
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.LudoBlue
import com.example.ui.theme.LudoGreen
import com.example.ui.theme.LudoRed
import com.example.ui.theme.TabletopCard
import com.example.ui.theme.TabletopElevated
import com.example.ui.theme.TabletopMidnight
import com.example.ui.theme.TabletopNavy
import kotlinx.coroutines.launch

internal fun openExternalUrl(
    context: Context,
    url: String,
    onError: (String) -> Unit
) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        onError("No web browser app found to open this link.")
    } catch (_: Exception) {
        onError("Unable to open link right now.")
    }
}

private fun openSupportEmailComposer(
    context: Context,
    supportEmail: String,
    subject: String,
    body: String,
    onOpened: () -> Unit,
    onUnavailable: () -> Unit
) {
    try {
        val mailtoUri = Uri.parse(
            "mailto:$supportEmail?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}"
        )
        val intent = Intent(Intent.ACTION_SENDTO, mailtoUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        onOpened()
    } catch (_: ActivityNotFoundException) {
        onUnavailable()
    } catch (_: Exception) {
        onUnavailable()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SupportAndPolicyScreen(
    initialTab: Int = 0,
    defaultSenderName: String = "",
    defaultSenderEmail: String = "",
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val supportEmail = stringResource(R.string.support_email)
    val websiteUrl = stringResource(R.string.developer_website_url)
    val privacyUrl = stringResource(R.string.privacy_policy_url)
    val developerName = stringResource(R.string.developer_name)
    val developerCountry = stringResource(R.string.developer_country)

    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }

    // Contact form state
    var senderName by remember(defaultSenderName) { mutableStateOf(defaultSenderName) }
    var senderEmail by remember(defaultSenderEmail) { mutableStateOf(defaultSenderEmail) }
    var selectedTopic by remember { mutableStateOf("Feedback") }
    var messageText by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }
    var submittedNotice by remember { mutableStateOf<String?>(null) }

    val showToast: (String) -> Unit = { msg ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        containerColor = TabletopMidnight,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(TabletopNavy, TabletopMidnight)))
                .padding(innerPadding)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("support_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_cd),
                            tint = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Support & Privacy",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                // Segmented tab switcher
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("tab_contact_us")
                    ) {
                        Text(stringResource(R.string.contact_support_title))
                    }
                    SegmentedButton(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("tab_privacy_policy")
                    ) {
                        Text(stringResource(R.string.privacy_policy_title))
                    }
                }

                if (selectedTab == 0) {
                    // Contact Form Card
                    Surface(
                        color = TabletopElevated,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, GoldPrimary.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(18.dp)
                        ) {
                            Text(
                                text = "Send Us a Message",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Have feedback, a bug report, or a question? Send a message directly to $supportEmail.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedTextField(
                                value = senderName,
                                onValueChange = {
                                    senderName = it.take(50)
                                    formError = null
                                },
                                label = { Text("Your Name") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("contact_name_input")
                            )

                            OutlinedTextField(
                                value = senderEmail,
                                onValueChange = {
                                    senderEmail = it.take(80)
                                    formError = null
                                },
                                label = { Text("Your Email (Optional)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("contact_email_input")
                            )

                            Text(
                                text = "Topic",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("Feedback", "Bug Report", "Online Match", "Privacy").forEach { topic ->
                                    FilterChip(
                                        selected = selectedTopic == topic,
                                        onClick = { selectedTopic = topic },
                                        label = { Text(topic) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = messageText,
                                onValueChange = {
                                    messageText = it.take(1000)
                                    formError = null
                                    submittedNotice = null
                                },
                                label = { Text("Message") },
                                placeholder = { Text("Describe your feedback or issue...") },
                                minLines = 4,
                                maxLines = 7,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("contact_message_input")
                            )

                            if (formError != null) {
                                Text(
                                    text = formError ?: "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFFFB4AB)
                                )
                            }

                            if (submittedNotice != null) {
                                Surface(
                                    color = LudoGreen.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = LudoGreen,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = submittedNotice ?: "",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color.White
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    val cleanName = senderName.trim()
                                    val cleanEmail = senderEmail.trim()
                                    val cleanMsg = messageText.trim()
                                    when {
                                        cleanName.isEmpty() -> formError = "Please enter your name."
                                        cleanEmail.isNotEmpty() && !Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches() ->
                                            formError = "Please enter a valid email address."
                                        cleanMsg.length < 5 -> formError = "Please write a brief message (at least 5 characters)."
                                        else -> {
                                            formError = null
                                            val subject = "[Voice Ludo Online - $selectedTopic] Message from $cleanName"
                                            val body = buildString {
                                                appendLine("Name: $cleanName")
                                                if (cleanEmail.isNotEmpty()) appendLine("Reply Email: $cleanEmail")
                                                appendLine("Topic: $selectedTopic")
                                                appendLine("App Version: ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})")
                                                appendLine()
                                                append(cleanMsg)
                                            }
                                            openSupportEmailComposer(
                                                context = context,
                                                supportEmail = supportEmail,
                                                subject = subject,
                                                body = body,
                                                onOpened = {
                                                    submittedNotice = "Opening your email app to send to $supportEmail."
                                                },
                                                onUnavailable = {
                                                    clipboard.setText(AnnotatedString(supportEmail))
                                                    submittedNotice = "No email app found. Support email ($supportEmail) copied to clipboard."
                                                }
                                            )
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GoldPrimary,
                                    contentColor = TabletopMidnight
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("contact_submit_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Send Message", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    // Privacy Policy Card & Full Online Policy Action
                    Surface(
                        color = TabletopElevated,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, GoldPrimary.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(18.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.PrivacyTip,
                                    contentDescription = null,
                                    tint = GoldBright,
                                    modifier = Modifier.size(26.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Voice Ludo Online Privacy Policy",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }

                            PolicyPoint(
                                title = "Offline & Guest Play",
                                body = "You can play Solo vs AI and Pass & Play without signing in. Match preferences and guest stats stay locally on your device."
                            )
                            PolicyPoint(
                                title = "Online Multiplayer & Google Sign-In",
                                body = "When you choose to sign in with Google for Online Multiplayer, we store your player profile name, match stats, and active game rooms securely in Firebase Firestore."
                            )
                            PolicyPoint(
                                title = "Live Voice Chat & Room Messages",
                                body = "In online rooms, players may optionally join live peer-to-peer voice chat (WebRTC audio) or send quick reactions and text chat. Voice audio is streamed live between room participants and is never recorded or stored on our servers. Room chat messages are synced via Firebase Firestore only for members of that room."
                            )
                            PolicyPoint(
                                title = "Advertising (Google AdMob)",
                                body = "Voice Ludo Online displays Banner and Interstitial ads provided by Google AdMob, which may use your device Advertising ID to deliver and measure ads."
                            )
                            PolicyPoint(
                                title = "Device Permissions",
                                body = "Voice Ludo Online uses Internet access and Advertising ID for online play and ads, and requests Microphone (RECORD_AUDIO) permission only if you tap Join Voice in an online room. We do not access your photos, camera, contacts, or location."
                            )
                            PolicyPoint(
                                title = "Questions & Data Requests",
                                body = "For privacy inquiries or data deletion requests, contact us at $supportEmail or review our full hosted Privacy Policy below."
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Button(
                                onClick = {
                                    openExternalUrl(context, privacyUrl, showToast)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GoldPrimary,
                                    contentColor = TabletopMidnight
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("open_full_privacy_policy_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Read Full Privacy Policy", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Developer Contact, Website & Policy Links Card (Always accessible)
                Text(
                    text = "Developer & Official Links",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )

                Surface(
                    color = TabletopCard,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, GoldPrimary.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
                        .testTag("developer_identity_card")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(GoldPrimary.copy(alpha = 0.16f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = "Developer",
                                tint = GoldBright,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = developerName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Developer • $developerCountry",
                                style = MaterialTheme.typography.bodySmall,
                                color = GoldBright
                            )
                            Text(
                                text = stringResource(
                                    R.string.app_version_format,
                                    BuildConfig.VERSION_NAME,
                                    BuildConfig.VERSION_CODE
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("support_app_version_label")
                            )
                        }
                    }
                }

                DeveloperLinkRow(
                    icon = Icons.Default.Email,
                    accent = GoldPrimary,
                    label = "Support Email",
                    value = supportEmail,
                    onClick = {
                        openSupportEmailComposer(
                            context = context,
                            supportEmail = supportEmail,
                            subject = "Voice Ludo Online Support",
                            body = "",
                            onOpened = {},
                            onUnavailable = {
                                clipboard.setText(AnnotatedString(supportEmail))
                                showToast("Copied email: $supportEmail")
                            }
                        )
                    },
                    onCopy = {
                        clipboard.setText(AnnotatedString(supportEmail))
                        showToast("Email copied to clipboard")
                    },
                    testTag = "link_support_email"
                )

                DeveloperLinkRow(
                    icon = Icons.Default.Language,
                    accent = LudoGreen,
                    label = stringResource(R.string.developer_website_title),
                    value = websiteUrl,
                    onClick = { openExternalUrl(context, websiteUrl, showToast) },
                    onCopy = {
                        clipboard.setText(AnnotatedString(websiteUrl))
                        showToast("Website link copied")
                    },
                    testTag = "link_developer_website"
                )

                DeveloperLinkRow(
                    icon = Icons.Default.Shield,
                    accent = LudoBlue,
                    label = stringResource(R.string.privacy_policy_title),
                    value = privacyUrl,
                    onClick = { openExternalUrl(context, privacyUrl, showToast) },
                    onCopy = {
                        clipboard.setText(AnnotatedString(privacyUrl))
                        showToast("Privacy Policy link copied")
                    },
                    testTag = "link_privacy_policy"
                )

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun PolicyPoint(
    title: String,
    body: String
) {
    Surface(
        color = TabletopCard,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = GoldBright
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DeveloperLinkRow(
    icon: ImageVector,
    accent: Color,
    label: String,
    value: String,
    onClick: () -> Unit,
    onCopy: () -> Unit,
    testTag: String
) {
    Surface(
        color = TabletopCard,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall,
                    color = GoldBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onCopy) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Copy $label",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
