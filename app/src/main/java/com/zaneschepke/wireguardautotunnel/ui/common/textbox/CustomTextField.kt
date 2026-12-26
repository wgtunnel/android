package com.zaneschepke.wireguardautotunnel.ui.common.textbox

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActionScope
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.zaneschepke.wireguardautotunnel.ui.LocalIsAndroidTV

@Composable
fun CustomTextField(
    value: String,
    modifier: Modifier = Modifier,
    textStyle: TextStyle =
        MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
    label: @Composable (() -> Unit)? = null,
    containerColor: Color,
    onValueChange: (value: String) -> Unit = {},
    singleLine: Boolean = true,
    placeholder: @Composable (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions(),
    keyboardActions: KeyboardActions = KeyboardActions(),
    supportingText: @Composable (() -> Unit)? = null,
    leading: @Composable (() -> Unit)? = null,
    trailing: @Composable ((Modifier) -> Unit)? = null,
    isError: Boolean = false,
    readOnly: Boolean = false,
    enabled: Boolean = true,
    textObfuscationMode: TextObfuscationMode? = null,
    inputTransformation: InputTransformation? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val state = rememberSyncedTextFieldState(value, onValueChange)
    var isFocused by remember { mutableStateOf(false) }
    val editable = enabled && !readOnly
    val mainFocusRequester = remember { FocusRequester() }
    val trailingFocusRequester = remember { FocusRequester() }
    val effectiveTextStyle =
        if (enabled) textStyle
        else textStyle.copy(color = textStyle.color.copy(alpha = DISABLED_ALPHA))
    val cursorBrush =
        SolidColor(if (isFocused) MaterialTheme.colorScheme.primary else Color.Transparent)
    val fieldModifier =
        modifier
            .focusRequester(mainFocusRequester)
            .focusProperties {
                canFocus = editable
                if (canFocus && trailing != null) right = trailingFocusRequester
            }
            .onFocusChanged { isFocused = it.isFocused }
    val lineLimits =
        if (singleLine || textObfuscationMode != null) TextFieldLineLimits.SingleLine
        else TextFieldLineLimits.MultiLine()
    val onKeyboardAction = keyboardActions.toHandler(keyboardOptions.imeAction)
    val decorator =
        OutlinedTextFieldDefaults.decorator(
            state = state,
            enabled = enabled,
            lineLimits = lineLimits,
            outputTransformation = null,
            interactionSource = interactionSource,
            label = label?.let { content -> { content() } },
            placeholder = placeholder,
            leadingIcon = leading,
            trailingIcon =
                trailing?.let {
                    {
                        it(
                            Modifier.focusRequester(trailingFocusRequester).focusProperties {
                                if (editable) left = mainFocusRequester
                            },
                        )
                    }
                },
            supportingText = supportingText,
            isError = isError,
            colors = fieldColors(containerColor),
            contentPadding =
                OutlinedTextFieldDefaults.contentPaddingWithoutLabel(top = 14.dp, bottom = 14.dp),
            container = { FieldContainer(enabled, isError, interactionSource, containerColor) },
        )

    if (textObfuscationMode != null) {
        BasicSecureTextField(
            state = state,
            modifier = fieldModifier,
            enabled = enabled,
            inputTransformation = inputTransformation,
            textStyle = effectiveTextStyle,
            keyboardOptions = keyboardOptions,
            onKeyboardAction = onKeyboardAction,
            interactionSource = interactionSource,
            cursorBrush = cursorBrush,
            decorator = decorator,
            textObfuscationMode = textObfuscationMode,
        )
    } else {
        BasicTextField(
            state = state,
            modifier = fieldModifier,
            enabled = enabled,
            readOnly = readOnly,
            inputTransformation = inputTransformation,
            textStyle = effectiveTextStyle,
            keyboardOptions = keyboardOptions,
            onKeyboardAction = onKeyboardAction,
            lineLimits = lineLimits,
            interactionSource = interactionSource,
            cursorBrush = cursorBrush,
            decorator = decorator,
        )
    }
}

/**
 * A [TextFieldState] that follows [value] and reports edits through [onValueChange], so callers
 * keep the plain value API. Filter input with an [InputTransformation], not in [onValueChange], so
 * rejected characters never show.
 */
@Composable
private fun rememberSyncedTextFieldState(
    value: String,
    onValueChange: (String) -> Unit,
): TextFieldState {
    val state = rememberTextFieldState(value)
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    // Edits sent up that the caller may not have applied yet
    val pending = remember { ArrayDeque<String>() }

    // A new value from outside, like a reset, replaces the text. Our own edits coming back don't,
    // so fast typing isn't undone by a value that's a frame behind.
    LaunchedEffect(value) {
        val echo = pending.indexOf(value)
        if (echo >= 0) {
            repeat(echo + 1) { pending.removeFirst() }
            return@LaunchedEffect
        }
        pending.clear()
        if (state.text.toString() != value) state.setTextAndPlaceCursorAtEnd(value)
    }

    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }
            .collect { text ->
                if (text == currentValue) return@collect
                pending.addLast(text)
                currentOnValueChange(text)
            }
    }
    return state
}

private const val DISABLED_ALPHA = 0.38f
private const val DISABLED_BORDER_ALPHA = 0.12f

@Composable
private fun fieldColors(containerColor: Color): TextFieldColors {
    return TextFieldDefaults.colors()
        .copy(
            disabledTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA),
            disabledLabelColor = MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA),
            disabledPlaceholderColor =
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = DISABLED_ALPHA),
            disabledLeadingIconColor =
                MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA),
            disabledTrailingIconColor =
                MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA),
            disabledSupportingTextColor =
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = DISABLED_ALPHA),
            disabledContainerColor = containerColor,
            focusedLabelColor = MaterialTheme.colorScheme.onSurface,
            focusedContainerColor = containerColor,
            unfocusedContainerColor = containerColor,
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            cursorColor = MaterialTheme.colorScheme.primary,
        )
}

@Composable
private fun FieldContainer(
    enabled: Boolean,
    isError: Boolean,
    interactionSource: MutableInteractionSource,
    containerColor: Color,
) {
    OutlinedTextFieldDefaults.Container(
        enabled = enabled,
        isError = isError,
        interactionSource = interactionSource,
        colors =
            TextFieldDefaults.colors()
                .copy(
                    errorContainerColor = containerColor,
                    disabledLabelColor =
                        MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA),
                    disabledContainerColor = containerColor,
                    disabledIndicatorColor =
                        MaterialTheme.colorScheme.onSurface.copy(
                            alpha = DISABLED_BORDER_ALPHA,
                        ),
                    focusedIndicatorColor = MaterialTheme.colorScheme.primary,
                    unfocusedIndicatorColor = MaterialTheme.colorScheme.outline,
                    focusedLabelColor = MaterialTheme.colorScheme.onSurface,
                    focusedContainerColor = containerColor,
                    unfocusedContainerColor = containerColor,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    cursorColor = MaterialTheme.colorScheme.primary,
                ),
        shape = RoundedCornerShape(8.dp),
        // On TV, as wide as the focus ring on other controls, so the selected field stands out
        focusedBorderThickness = if (LocalIsAndroidTV.current) 2.dp else 0.5.dp,
        unfocusedBorderThickness = 0.5.dp,
        modifier = Modifier.height(48.dp),
    )
}

/** Runs the matching [KeyboardActions] callback, or the default action when there's none. */
private fun KeyboardActions.toHandler(imeAction: ImeAction) =
    KeyboardActionHandler { performDefaultAction ->
        val action =
            when (imeAction) {
                ImeAction.Done -> onDone
                ImeAction.Go -> onGo
                ImeAction.Next -> onNext
                ImeAction.Previous -> onPrevious
                ImeAction.Search -> onSearch
                ImeAction.Send -> onSend
                else -> null
            }
        if (action == null) {
            performDefaultAction()
        } else {
            val scope =
                object : KeyboardActionScope {
                    override fun defaultKeyboardAction(imeAction: ImeAction) =
                        performDefaultAction()
                }
            scope.action()
        }
    }
