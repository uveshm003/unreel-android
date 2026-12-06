package io.github.uveshm003.unreel

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.BadParcelableException
import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import io.github.uveshm003.unreel.core.data.ProtectionActivity
import io.github.uveshm003.unreel.core.data.ProtectionSettingsRepository
import io.github.uveshm003.unreel.core.designsystem.component.PrimaryButton
import io.github.uveshm003.unreel.core.model.ProtectedApp
import io.github.uveshm003.unreel.core.ui.OverviewPage
import io.github.uveshm003.unreel.feature.settings.SettingsViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Only a user-selected, single YouTube Shorts URL is accepted. Its identifier stays in memory. */
@AndroidEntryPoint
class SharedShortActivity : AppCompatActivity() {
    private val settings by viewModels<SettingsViewModel>()

    @Inject lateinit var policies: ProtectionSettingsRepository

    @Inject lateinit var activity: ProtectionActivity
    private var error by mutableStateOf<Int?>(null)
    private var opening by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = sharedShortId(intent)
        setUnreelContent(settings) {
            val description = if (id == null) R.string.shared_invalid else R.string.shared_body
            OverviewPage(
                stringResource(R.string.shared_title),
                stringResource(description),
                Modifier.safeDrawingPadding(),
            ) {
                if (id != null) {
                    PrimaryButton(stringResource(R.string.shared_play), { open(id) }, enabled = !opening)
                }
                error?.let {
                    Text(
                        stringResource(it),
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }

    private fun open(id: String) {
        if (opening) return
        opening = true
        error = null
        lifecycleScope.launch {
            try {
                val policy = policies.settings.first().getValue(ProtectedApp.YouTube.packageName)
                val single = policy.allowOneBlockScroll && !activity.window.first().contains(activity.now())
                val path = if (single) "watch?v=$id" else "shorts/$id"
                startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/$path"))
                        .setPackage(ProtectedApp.YouTube.packageName),
                )
                finish()
            } catch (_: ActivityNotFoundException) {
                error = R.string.shared_error
            } catch (_: IOException) {
                error = R.string.shared_policy_error
            } catch (_: SecurityException) {
                error = R.string.shared_error
            } finally {
                opening = false
            }
        }
    }
}

internal fun sharedShortId(intent: Intent): String? {
    if (intent.action != Intent.ACTION_SEND || intent.type != "text/plain") return null
    return try {
        sharedShortId(intent.getCharSequenceExtra(Intent.EXTRA_TEXT))
    } catch (_: BadParcelableException) {
        null
    }
}

private val shortUrl =
    Regex("""https://(?:(?:www|m)\.)?youtube\.com/shorts/([A-Za-z0-9_-]{11})/?(?:\?[^\s#]*)?(?:#[^\s]*)?""")
internal fun sharedShortId(value: CharSequence?): String? {
    if (value == null || value.length > MAX_SHARE_LENGTH) return null
    return shortUrl.matchEntire(value.toString().trim())?.groupValues?.get(1)
}

private const val MAX_SHARE_LENGTH = 8_192
