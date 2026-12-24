package com.voiceinput.assistant.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.voiceinput.assistant.AppContainer
import com.voiceinput.assistant.R
import com.voiceinput.assistant.data.model.CustomServer
import com.voiceinput.assistant.data.model.Provider
import com.voiceinput.assistant.data.network.TranscriptionException
import com.voiceinput.assistant.data.repository.Settings
import com.voiceinput.assistant.ui.components.AppIcon
import com.voiceinput.assistant.ui.components.IconAction
import com.voiceinput.assistant.ui.components.ListRow
import com.voiceinput.assistant.ui.components.openWeb
import kotlinx.coroutines.launch

/** All providers. The chosen one opens and shows its key and models. */
@Composable
fun ProviderPicker(container: AppContainer, settings: Settings) = Column(Modifier.selectableGroup()) {
    val config = container.configuration
    // Remembered, so that going back to a provider brings back the model that was used there.
    val models = remember { mutableMapOf(settings.model.provider to settings.model) }
    for (provider in Provider.entries) {
        val chosen = settings.model.provider == provider
        Surface(
            Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
            shape = RoundedCornerShape(24.dp),
            color = if (chosen) MaterialTheme.colorScheme.surfaceContainer else Color.Transparent
        ) {
            Column {
                ListRow(
                    provider.displayName, provider.summary,
                    Modifier.selectable(chosen, role = Role.RadioButton) {
                        models[settings.model.provider] = settings.model
                        config.setModel(models[provider] ?: provider.models.first())
                    },
                    leading = { RadioButton(chosen, onClick = null) },
                    trailing = {
                        if (settings.isReady(provider)) {
                            AppIcon(R.drawable.ic_check, "Ready to use", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                )
                AnimatedVisibility(chosen) { ProviderDetails(container, settings, provider) }
            }
        }
    }
}

private sealed class Check {
    data object Running : Check()
    data object Works : Check()
    data class Failed(val message: String) : Check()
}

@Composable
private fun ProviderDetails(container: AppContainer, settings: Settings, provider: Provider) {
    val config = container.configuration
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hasKey = provider in settings.withKey
    val custom = provider == Provider.CUSTOM

    // Not saved with the screen, because Android writes that to the phone unencrypted.
    var key by remember { mutableStateOf("") }
    var changing by rememberSaveable { mutableStateOf(false) }
    var address by rememberSaveable { mutableStateOf(settings.customUrl) }
    var model by rememberSaveable { mutableStateOf(settings.customModel) }
    var check by remember { mutableStateOf<Check?>(null) }

    fun saveAndCheck() {
        if (check == Check.Running) return
        if (custom) {
            if (CustomServer.endpoint(address) == null) {
                check = Check.Failed("This address can't be used. It has to start with https://, except on your own network.")
                return
            }
            config.setCustomServer(address, model)
        }
        if (key.isNotBlank()) {
            try {
                config.setApiKey(provider, key)
            } catch (e: Exception) {
                check = Check.Failed("This phone couldn't store the key safely, so it wasn't saved. Restart the phone and try again.")
                return
            }
            key = ""
            changing = false
        }
        check = Check.Running
        scope.launch {
            check = try {
                container.dictations.testConnection(config.config())
                Check.Works
            } catch (e: TranscriptionException) {
                Check.Failed(e.message.replace('\n', ' '))
            }
        }
    }

    Column(
        Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (provider.models.size > 1) Column(Modifier.selectableGroup().padding(start = 36.dp)) {
            for (choice in provider.models) Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(settings.model == choice, role = Role.RadioButton) {
                    config.setModel(choice)
                },
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(settings.model == choice, onClick = null)
                Text(choice.displayName)
            }
        }

        if (custom) {
            Field("Address", address, "https://my-server.example", KeyboardType.Uri) { address = it; check = null }
            Field("Model", model, "Leave empty if your server doesn't need one") { model = it; check = null }
        }

        if (hasKey && !changing) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Key saved and encrypted", Modifier.weight(1f))
                TextButton({ changing = true; check = null }) { Text("Change") }
                TextButton({ config.setApiKey(provider, ""); check = null }) { Text("Remove") }
            }
        } else {
            KeyField(provider, key, onDone = ::saveAndCheck) { key = it; check = null }
            if (provider.keyUrl.isNotEmpty()) {
                TextButton({ context.openWeb(provider.keyUrl) }) { Text("Get a key from ${provider.displayName}") }
            }
        }

        provider.vocabularyNote?.takeIf { settings.vocabulary.isNotEmpty() }?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        val typed = key.isNotBlank()
        Button(
            ::saveAndCheck, Modifier.fillMaxWidth().heightIn(min = 52.dp),
            enabled = check != Check.Running && (typed || (hasKey && !changing) || (custom && address.isNotBlank()))
        ) {
            Text(
                when {
                    check == Check.Running -> "Checking"
                    typed || custom || !hasKey || changing -> "Save and check"
                    else -> "Check that it works"
                }
            )
        }
        when (val result = check) {
            Check.Works -> Result("It works. You can start dictating.", MaterialTheme.colorScheme.primary)
            is Check.Failed -> Result(result.message, MaterialTheme.colorScheme.error)
            else -> Unit
        }
    }
}

@Composable
private fun Result(text: String, color: Color) {
    val place = remember { BringIntoViewRequester() }
    LaunchedEffect(text) { place.bringIntoView() }
    Text(
        text, Modifier.bringIntoViewRequester(place).semantics { liveRegion = LiveRegionMode.Polite },
        color = color, style = MaterialTheme.typography.bodyMedium
    )
}

@Composable
private fun Field(label: String, value: String, hint: String, type: KeyboardType = KeyboardType.Text, onChange: (String) -> Unit) =
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth(),
        label = { Text(label) }, placeholder = { Text(hint) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = type, autoCorrectEnabled = false, imeAction = ImeAction.Next),
        shape = RoundedCornerShape(16.dp)
    )

@Composable
private fun KeyField(provider: Provider, value: String, onDone: () -> Unit, onChange: (String) -> Unit) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth(),
        label = { Text(if (provider == Provider.CUSTOM) "Key (optional)" else "API key") },
        placeholder = { Text(provider.keyHint) },
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = { IconAction(R.drawable.ic_show, if (visible) "Hide key" else "Show key") { visible = !visible } },
        // As a password, keyboards don't learn it or suggest it later.
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { if (value.isNotBlank()) onDone() }),
        shape = RoundedCornerShape(16.dp)
    )
}
