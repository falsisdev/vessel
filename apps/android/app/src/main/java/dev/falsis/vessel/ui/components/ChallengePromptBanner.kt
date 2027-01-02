package dev.falsis.vessel.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.falsis.vessel.data.VesselRepository
import dev.falsis.vessel.ui.i18n.VesselI18n
import dev.falsis.vessel.ui.theme.LocalIsTvLayout
import dev.falsis.vessel.ui.theme.LocalVesselPalette
import kotlinx.coroutines.launch

data class ParsedChallengeError(
    val pluginId: String,
    val host: String,
    val url: String,
)

private val CHALLENGE_ERROR_REGEX = Regex(
    """\[VesselChallengeRequiredError\]: plugin '([^']+)' requires browser verification for '([^']+)' \((.+)\)""",
)

fun parseChallengeRequiredError(errorMessage: String?): ParsedChallengeError? {
    if (errorMessage.isNullOrBlank()) return null
    val match = CHALLENGE_ERROR_REGEX.find(errorMessage) ?: return null
    return ParsedChallengeError(
        pluginId = match.groupValues[1],
        host = match.groupValues[2],
        url = match.groupValues[3],
    )
}

@Composable
fun ChallengePromptBanner(
    challenge: ParsedChallengeError,
    repo: VesselRepository,
    title: String? = null,
    onVerified: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVesselPalette.current
    val isTv = LocalIsTvLayout.current
    val scope = rememberSafeCoroutineScope(repo)
    var verifying by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.bgSurface,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Security,
                contentDescription = null,
                tint = palette.warning,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (!title.isNullOrBlank()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary,
                    )
                }
                Text(
                    text = if (isTv) {
                        VesselI18n.tr("overlay.challenge_tv_unsupported")
                    } else {
                        VesselI18n.tr("overlay.challenge_required_desc").replace("{host}", challenge.host)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted,
                )
            }
            if (!isTv) {
                VesselButton(
                    onClick = {
                        if (verifying) return@VesselButton
                        verifying = true
                        scope.launch {
                            try {
                                repo.solveChallengeInteractive(challenge.url)
                                repo.notify(VesselI18n.tr("overlay.challenge_verified"))
                                onVerified()
                            } catch (err: Throwable) {
                                val msg = err.message ?: err.toString()
                                if (!msg.contains("VesselCancelledError")) {
                                    repo.notify(msg)
                                }
                            } finally {
                                verifying = false
                            }
                        }
                    },
                ) {
                    if (verifying) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = palette.bgBase,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(VesselI18n.tr("overlay.challenge_verifying"))
                    } else {
                        Text(VesselI18n.tr("overlay.challenge_verify_btn"))
                    }
                }
            }
        }
    }
}
