package com.voiceinput.assistant.ui.components

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.voiceinput.assistant.R
import com.voiceinput.assistant.data.model.Provider
import com.voiceinput.assistant.data.repository.Settings

@Composable
fun AppIcon(@DrawableRes icon: Int, description: String?, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.onSurfaceVariant) =
    Icon(painterResource(icon), description, modifier, tint)

@Composable
fun IconAction(@DrawableRes icon: Int, description: String, onClick: () -> Unit) =
    IconButton(onClick) { AppIcon(icon, description) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Screen(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    content: @Composable (PaddingValues) -> Unit
) = Scaffold(
    topBar = {
        TopAppBar(
            title = { Text(title, Modifier.semantics { heading() }) },
            navigationIcon = { IconAction(R.drawable.ic_back, "Back", onBack) },
            actions = actions,
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
        )
    },
    snackbarHost = { SnackbarHost(snackbar) },
    content = content
)

/** A screen whose content scrolls as one piece, and isn't stretched on a tablet. */
@Composable
fun ScrollingScreen(title: String, onBack: () -> Unit, content: @Composable () -> Unit) =
    Screen(title, onBack) { padding ->
        Column(
            // The keyboard makes the scrolling area smaller, so that the field in use is moved into view.
            Modifier.imePadding().verticalScroll(rememberScrollState()).padding(padding).padding(bottom = 32.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxWidth()) { content() }
        }
    }

/** One line in a list: what it is, what it is set to, and what a tap does. */
@Composable
fun ListRow(
    title: String,
    summary: String? = null,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) = Row(
    modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 20.dp, vertical = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(16.dp),
    verticalAlignment = Alignment.CenterVertically
) {
    leading?.invoke()
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (summary != null) {
            Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    trailing?.invoke()
}

@Composable
fun LinkRow(title: String, summary: String? = null, onClick: () -> Unit) =
    ListRow(title, summary, Modifier.clickable(onClick = onClick), trailing = { AppIcon(R.drawable.ic_chevron, null) })

@Composable
fun SwitchRow(title: String, summary: String?, checked: Boolean, onChange: (Boolean) -> Unit) = ListRow(
    title, summary,
    Modifier.toggleable(checked, role = Role.Switch, onValueChange = onChange),
    trailing = { Switch(checked, onCheckedChange = null) }
)

@Composable
fun RadioRow(title: String, summary: String? = null, selected: Boolean, onClick: () -> Unit) = ListRow(
    title, summary,
    Modifier.selectable(selected, role = Role.RadioButton, onClick = onClick),
    leading = { RadioButton(selected, onClick = null) }
)

@Composable
fun Note(text: String, modifier: Modifier = Modifier) = Text(
    text, modifier.padding(horizontal = 20.dp, vertical = 8.dp),
    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
)

/** Android 13 and later show by themselves that something was copied. */
fun Context.copy(text: String, message: String = "Copied") {
    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("mutype", text))
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) toast(message)
}

fun Context.toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

fun Context.share(text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    open(Intent.createChooser(send, null))
}

fun Context.openWeb(address: String) = open(Intent(Intent.ACTION_VIEW, Uri.parse(address)))

/** Opens another app or a system screen. Some phones lack one that is expected. */
fun Context.open(intent: Intent) {
    try {
        startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        toast("This phone has no app for that.")
    }
}

fun Settings.describeModel(): String {
    val name = if (model.provider == Provider.CUSTOM) customModel else model.displayName
    return listOf(model.provider.displayName, name).filter { it.isNotBlank() }.joinToString(", ")
}
