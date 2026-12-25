package com.avalibeyaz.notlar.ui

import android.content.Intent
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.rememberAsyncImagePainter
import com.avalibeyaz.notlar.R
import com.avalibeyaz.notlar.data.RatingManager

const val PLAY_STORE_URL = "https://play.google.com/store/apps/details?id=com.avalibeyaz.notlar"

@Composable
fun AboutDialog(
    versionName: String,
    versionCode: Long,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scrollState = rememberScrollState()

    val shareText = stringResource(id = R.string.share_app_text)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight()
                .heightIn(max = 650.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
                    .verticalScroll(scrollState),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Image(
                        painter = rememberAsyncImagePainter(model = R.mipmap.ic_launcher_round),
                        contentDescription = null,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(id = R.string.version_format, "$versionName ($versionCode)"),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val developerName = "Av. Arb. Ali BEYAZ"
                    val fullText = "$developerName tarafından geliştirilmiştir"
                    val primaryColor = MaterialTheme.colorScheme.primary
                    val annotatedString = remember(fullText, developerName, primaryColor) {
                        buildAnnotatedString {
                            val startIndex = fullText.indexOf(developerName)
                            if (startIndex >= 0) {
                                val endIndex = startIndex + developerName.length
                                append(fullText.substring(0, startIndex))
                                withStyle(
                                    style = SpanStyle(
                                        fontWeight = FontWeight.Bold,
                                        color = primaryColor
                                    )
                                ) {
                                    append(developerName)
                                }
                                append(fullText.substring(endIndex))
                            } else {
                                append(fullText)
                            }
                        }
                    }
                    Text(
                        text = annotatedString,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { uriHandler.openUri("https://play.google.com/store/apps/dev?id=7151352283335148297") }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(id = R.string.about_app_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                    val shareAppDesc = stringResource(id = R.string.share_app)
                    AboutLinkItem(
                        icon = Icons.Default.Share,
                        description = shareAppDesc,
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "$shareText\n$PLAY_STORE_URL")
                            }
                            context.startActivity(Intent.createChooser(shareIntent, shareAppDesc))
                        }
                    )

                    AboutLinkItem(
                        icon = ImageVector.vectorResource(id = R.drawable.ic_whatsapp),
                        description = stringResource(id = R.string.report_bug),
                        onClick = { uriHandler.openUri("https://wa.me/AvAliBEYAZ") }
                    )

                    val isPlayStoreInstall = remember(context) {
                        try {
                            val installer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
                            } else {
                                @Suppress("DEPRECATION")
                                context.packageManager.getInstallerPackageName(context.packageName)
                            }
                            installer == "com.android.vending"
                        } catch (_: Exception) {
                            false
                        }
                    }

                    if (isPlayStoreInstall) {
                        AboutLinkItem(
                            icon = Icons.Default.Shop,
                            description = stringResource(id = R.string.rate_app),
                            onClick = { RatingManager.launchRatingAndStoreFlow(context) }
                        )
                    }

                    AboutLinkItem(
                        icon = Icons.Default.Security,
                        description = stringResource(id = R.string.privacy_policy),
                        onClick = { uriHandler.openUri("https://github.com/symbuzzer/Notlar#gizlilik") }
                    )

                    val disclaimerAcceptedDate = remember(context) {
                        com.avalibeyaz.notlar.data.DisclaimerManager.getDisclaimerAcceptedDateFormatted(context)
                    }
                    val disclaimerText = if (disclaimerAcceptedDate != null) {
                        val baseText = stringResource(id = R.string.disclaimer)
                        val dateText = stringResource(id = R.string.disclaimer_accepted_at, disclaimerAcceptedDate)
                        buildAnnotatedString {
                            append(baseText)
                            withStyle(
                                SpanStyle(
                                    fontStyle = FontStyle.Italic,
                                    fontSize = MaterialTheme.typography.labelSmall.fontSize,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            ) {
                                append(dateText)
                            }
                        }
                    } else {
                        buildAnnotatedString {
                            append(stringResource(id = R.string.disclaimer))
                        }
                    }

                    AboutLinkItem(
                        icon = Icons.Default.Gavel,
                        description = disclaimerText,
                        onClick = { uriHandler.openUri("https://github.com/symbuzzer/Evrak#sorumluluk-reddi") }
                    )

                    AboutLinkItem(
                        icon = Icons.AutoMirrored.Filled.Article,
                        description = stringResource(id = R.string.open_source_libraries),
                        onClick = { uriHandler.openUri("https://github.com/symbuzzer/Notlar#kullan%C4%B1lan-k%C3%BCt%C3%BCphaneler-ve-lisanslar%C4%B1") }
                    )

                    AboutLinkItem(
                        icon = Icons.Default.Code,
                        description = stringResource(id = R.string.source_code_github),
                        onClick = { uriHandler.openUri("https://github.com/symbuzzer/Notlar") }
                    )
                }
            }
        }
    }
}

@Composable
private fun AboutLinkItem(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit
) {
    AboutLinkItem(icon = icon, description = AnnotatedString(description), onClick = onClick)
}

@Composable
private fun AboutLinkItem(
    icon: ImageVector,
    description: AnnotatedString,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(28.dp),
            tint = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}
