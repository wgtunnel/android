package com.zaneschepke.wireguardautotunnel.ui.common.textbox

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActionScope
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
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
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    if (textObfuscationMode != null) {
        SecureTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            textStyle = textStyle,
            label = label,
            containerColor = containerColor,
            placeholder = placeholder,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            supportingText = supportingText,
            leading = leading,
            trailing = trailing,
            isError = isError,
            enabled = enabled,
            textObfuscationMode = textObfuscationMode,
            interactionSource = interactionSource,
        )
        return
    }
    var isFocused by remember { mutableStateOf(false) }
    var textFieldValueState by remember { mutableStateOf(TextFieldValue(text = value)) }
    val textFieldValue =
        remember(value, textFieldValueState) {
            if (textFieldValueState.text == value) {
                textFieldValueState
            } else {
                textFieldValueState.copy(text = value, selection = TextRange(value.length))
            }
        }

    val cursorBrush =
        if (isFocused) SolidColor(MaterialTheme.colorScheme.primary)
        else SolidColor(Color.Transparent)
    val editable = enabled && !readOnly
    val mainFocusRequester = remember { FocusRequester() }
    val trailingFocusRequester = remember { FocusRequester() }
    val effectiveTextStyle =
        if (enabled) {
            textStyle
        } else {
            textStyle.copy(color = textStyle.color.copy(alpha = DISABLED_ALPHA))
        }

    BasicTextField(
        value = textFieldValue,
        textStyle = effectiveTextStyle,
        onValueChange = { newTextFieldValue ->
            textFieldValueState = newTextFieldValue
            if (value != newTextFieldValue.text) {
                onValueChange(newTextFieldValue.text)
            }
        },
        keyboardActions = keyboardActions,
        keyboardOptions = keyboardOptions,
        readOnly = readOnly,
        cursorBrush = cursorBrush,
        modifier =
            modifier
                .focusRequester(mainFocusRequester)
                .focusProperties {
                    canFocus = editable
                    if (canFocus && trailing != null) {
                        right = trailingFocusRequester
                    }
                }
                .onFocusChanged { focusState -> isFocused = focusState.isFocused },
        interactionSource = interactionSource,
        enabled = enabled,
        singleLine = singleLine,
    ) {
        OutlinedTextFieldDefaults.DecorationBox(
            value = value,
            innerTextField = it,
            placeholder = placeholder,
            contentPadding =
                OutlinedTextFieldDefaults.contentPaddingWithoutLabel(top = 14.dp, bottom = 14.dp),
            leadingIcon = leading,
            trailingIcon =
                if (trailing != null) {
                    {
                        trailing(
                            Modifier.focusRequester(trailingFocusRequester).focusProperties {
                                if (editable) {
                                    left = mainFocusRequester
                                }
                            },
                        )
                    }
                } else null,
            singleLine = singleLine,
            supportingText = supportingText,
            colors = fieldColors(containerColor),
            enabled = enabled,
            label = label,
            visualTransformation = VisualTransformation.None,
            interactionSource = interactionSource,
            container = {
                FieldContainer(enabled, isError, interactionSource, containerColor)
            },
        )
    }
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
        focusedBorderThickness = 0.5.dp,
        unfocusedBorderThickness = 0.5.dp,
        modifier = Modifier.height(48.dp),
    )
}

/** A password field that masks its text and can't be copied from. */
@Composable
private fun SecureTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier,
    textStyle: TextStyle,
    label: @Composable (() -> Unit)?,
    containerColor: Color,
    placeholder: @Composable (() -> Unit)?,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    supportingText: @Composable (() -> Unit)?,
    leading: @Composable (() -> Unit)?,
    trailing: @Composable ((Modifier) -> Unit)?,
    isError: Boolean,
    enabled: Boolean,
    textObfuscationMode: TextObfuscationMode,
    interactionSource: MutableInteractionSource,
) {
    val state = rememberTextFieldState(value)
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    LaunchedEffect(value) {
        if (state.text.toString() != value) state.setTextAndPlaceCursorAtEnd(value)
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }
            .collect { if (it != currentValue) currentOnValueChange(it) }
    }

    var isFocused by remember { mutableStateOf(false) }
    val mainFocusRequester = remember { FocusRequester() }
    val trailingFocusRequester = remember { FocusRequester() }
    val effectiveTextStyle =
        if (enabled) textStyle
        else textStyle.copy(color = textStyle.color.copy(alpha = DISABLED_ALPHA))

    BasicSecureTextField(
        state = state,
        modifier =
            modifier
                .focusRequester(mainFocusRequester)
                .focusProperties {
                    canFocus = enabled
                    if (canFocus && trailing != null) right = trailingFocusRequester
                }
                .onFocusChanged { isFocused = it.isFocused },
        enabled = enabled,
        textStyle = effectiveTextStyle,
        keyboardOptions = keyboardOptions,
        onKeyboardAction = keyboardActions.toHandler(keyboardOptions.imeAction),
        interactionSource = interactionSource,
        cursorBrush =
            SolidColor(if (isFocused) MaterialTheme.colorScheme.primary else Color.Transparent),
        textObfuscationMode = textObfuscationMode,
        decorator =
            OutlinedTextFieldDefaults.decorator(
                state = state,
                enabled = enabled,
                lineLimits = TextFieldLineLimits.SingleLine,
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
                                    if (enabled) left = mainFocusRequester
                                },
                            )
                        }
                    },
                supportingText = supportingText,
                isError = isError,
                colors = fieldColors(containerColor),
                contentPadding =
                    OutlinedTextFieldDefaults.contentPaddingWithoutLabel(
                        top = 14.dp,
                        bottom = 14.dp,
                    ),
                container = { FieldContainer(enabled, isError, interactionSource, containerColor) },
            ),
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
