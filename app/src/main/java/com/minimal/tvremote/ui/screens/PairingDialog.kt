package com.minimal.tvremote.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minimal.tvremote.PairingUi
import com.minimal.tvremote.RemoteViewModel
import kotlinx.coroutines.delay

@Composable
fun PairingDialog(vm: RemoteViewModel) {
    val state by vm.pairingUi.collectAsStateWithLifecycle()
    if (state == PairingUi.Idle) return
    Dialog(
        onDismissRequest = vm::cancelPairing,
        properties = DialogProperties(dismissOnClickOutside = false, usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
        ) {
            AnimatedContent(
                targetState = state,
                contentKey = { it::class },
                transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.96f)) togetherWith fadeOut() },
                label = "pairing",
            ) { s ->
                Column(
                    Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    when (s) {
                        is PairingUi.Connecting -> {
                            ContainedLoadingIndicator(Modifier.size(64.dp))
                            Spacer(Modifier.height(20.dp))
                            Text("Connecting to ${s.device.name}…", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(16.dp))
                            TextButton(onClick = vm::cancelPairing) { Text("Cancel") }
                        }
                        is PairingUi.AwaitingCode -> CodeEntry(s, onSubmit = vm::submitCode, onCancel = vm::cancelPairing)
                        is PairingUi.Failed -> {
                            Icon(Icons.Rounded.LinkOff, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(36.dp))
                            Spacer(Modifier.height(16.dp))
                            Text(s.message, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(20.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = vm::cancelPairing) { Text("Cancel") }
                                Button(onClick = { vm.startPairing(s.device) }) { Text("Try again") }
                            }
                        }
                        PairingUi.Idle -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun CodeEntry(state: PairingUi.AwaitingCode, onSubmit: (String) -> Unit, onCancel: () -> Unit) {
    var code by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val shake = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        delay(200)
        focus.requestFocus()
    }
    LaunchedEffect(state.errorCount) {
        if (state.errorCount == 0) return@LaunchedEffect
        code = ""
        shake.animateTo(0f, keyframes {
            durationMillis = 420
            -18f at 60; 16f at 120; -12f at 180; 8f at 240; -4f at 300; 0f at 420
        })
    }

    Box(
        Modifier.size(56.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Link, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(28.dp))
    }
    Spacer(Modifier.height(12.dp))
    Text("Enter the code on your TV", style = MaterialTheme.typography.headlineSmallEmphasized, textAlign = TextAlign.Center)
    Spacer(Modifier.height(6.dp))
    Text(
        "${state.device.name} is showing a 6-character code.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(20.dp))

    BasicTextField(
        value = code,
        onValueChange = { input ->
            val clean = input.uppercase().filter { it in "0123456789ABCDEF" }.take(6)
            code = clean
            if (clean.length == 6) onSubmit(clean)
        },
        enabled = !state.verifying,
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Ascii,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { if (code.length == 6) onSubmit(code) }),
        modifier = Modifier.focusRequester(focus).graphicsLayer { translationX = shake.value.dp.toPx() },
        decorationBox = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(6) { i -> CodeCell(char = code.getOrNull(i), focused = i == code.length, error = state.error != null) }
            }
        },
    )

    Spacer(Modifier.height(12.dp))
    Box(Modifier.height(40.dp), contentAlignment = Alignment.Center) {
        when {
            state.verifying -> LoadingIndicator(Modifier.size(40.dp))
            state.error != null -> Text(
                state.error,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = onCancel) { Text("Cancel") }
        Spacer(Modifier.size(8.dp))
        Button(onClick = { onSubmit(code) }, enabled = code.length == 6 && !state.verifying) { Text("Pair") }
    }
}

@Composable
private fun CodeCell(char: Char?, focused: Boolean, error: Boolean) {
    val colors = MaterialTheme.colorScheme
    val border by animateColorAsState(
        when {
            error -> colors.error
            focused -> colors.primary
            char != null -> colors.outline
            else -> colors.outlineVariant
        },
        label = "cellBorder",
    )
    Box(
        Modifier
            .size(width = 40.dp, height = 52.dp)
            .border(if (focused) 2.dp else 1.dp, border, MaterialTheme.shapes.small)
            .background(colors.surfaceContainerHighest, MaterialTheme.shapes.small),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = char,
            transitionSpec = {
                scaleIn(spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium), initialScale = 0.4f) + fadeIn() togetherWith fadeOut()
            },
            label = "cellChar",
        ) { c ->
            Text(
                c?.toString() ?: "",
                style = MaterialTheme.typography.headlineSmall,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
