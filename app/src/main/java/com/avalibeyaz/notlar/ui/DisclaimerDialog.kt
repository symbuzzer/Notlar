package com.avalibeyaz.notlar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.avalibeyaz.notlar.R
import com.avalibeyaz.notlar.data.DisclaimerManager

@Composable
fun DisclaimerDialog(
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var hasClickedLink by rememberSaveable { mutableStateOf(false) }
    var secondsRemaining by rememberSaveable { mutableStateOf(5) }

    LaunchedEffect(hasClickedLink) {
        if (hasClickedLink) {
            for (i in 5 downTo 1) {
                secondsRemaining = i
                kotlinx.coroutines.delay(1000)
            }
            secondsRemaining = 0
        }
    }

    BackHandler {
        onDecline()
    }

    Dialog(
        onDismissRequest = onDecline,
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 420.dp)
                .wrapContentHeight()
                .heightIn(max = 650.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.Gavel,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = stringResource(id = R.string.disclaimer_dialog_title),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (!hasClickedLink) {
                                    hasClickedLink = true
                                }
                                uriHandler.openUri("https://github.com/symbuzzer/Notlar#sorumluluk-reddi")
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(id = R.string.disclaimer_dialog_message),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                val isEnabled = hasClickedLink && secondsRemaining == 0
                val acceptBaseText = stringResource(id = R.string.disclaimer_accept)
                val acceptText = when {
                    !hasClickedLink -> acceptBaseText
                    secondsRemaining > 0 -> "$acceptBaseText (${secondsRemaining}s)"
                    else -> acceptBaseText
                }
                val acceptCountdownSample = "$acceptBaseText (5s)"
                val declineText = stringResource(id = R.string.disclaimer_decline)

                @Suppress("UnusedBoxWithConstraintsScope")
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val spacing = 8.dp
                    val buttonHorizontalPadding = 8.dp
                    val rowWidthPx = constraints.maxWidth.toFloat()
                    val density = LocalDensity.current
                    val maxTextWidthPx = with(density) {
                        val buttonWidthPx = (rowWidthPx - spacing.toPx()) / 2f
                        (buttonWidthPx - buttonHorizontalPadding.toPx() * 2f).coerceAtLeast(1f)
                    }

                    val textMeasurer = rememberTextMeasurer()
                    val baseStyle = MaterialTheme.typography.labelLarge
                    val fittedFontSize = remember(
                        maxTextWidthPx,
                        declineText,
                        acceptCountdownSample,
                        baseStyle,
                        density.fontScale
                    ) {
                        val startSp = if (baseStyle.fontSize.isSpecified) baseStyle.fontSize.value else 14f
                        val minSp = (9f / density.fontScale).coerceIn(5f, 9f)
                        var candidateSp = startSp
                        while (candidateSp > minSp) {
                            val testStyle = baseStyle.copy(fontSize = candidateSp.sp)
                            val declineResult = textMeasurer.measure(
                                text = declineText,
                                style = testStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                            val acceptResult = textMeasurer.measure(
                                text = acceptCountdownSample,
                                style = testStyle,
                                maxLines = 1,
                                softWrap = false
                            )
                            if (declineResult.size.width <= maxTextWidthPx &&
                                acceptResult.size.width <= maxTextWidthPx
                            ) {
                                break
                            }
                            candidateSp -= 0.5f
                        }
                        candidateSp.coerceAtLeast(minSp).sp
                    }

                    val buttonTextStyle = baseStyle.copy(fontSize = fittedFontSize)
                    val buttonPadding = PaddingValues(horizontal = buttonHorizontalPadding, vertical = 10.dp)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onDecline,
                            modifier = Modifier.weight(1f),
                            contentPadding = buttonPadding
                        ) {
                            Text(
                                text = declineText,
                                style = buttonTextStyle,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }

                        Button(
                            enabled = isEnabled,
                            onClick = {
                                DisclaimerManager.setDisclaimerAccepted(context)
                                onAccept()
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = buttonPadding
                        ) {
                            Text(
                                text = acceptText,
                                style = buttonTextStyle,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}
