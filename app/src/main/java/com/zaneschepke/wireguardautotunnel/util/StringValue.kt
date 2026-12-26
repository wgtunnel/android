package com.zaneschepke.wireguardautotunnel.util

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import co.touchlab.kermit.Logger
import java.util.IllegalFormatException

private val log = Logger.withTag("StringValue")

sealed class StringValue {
    data class DynamicString(val value: String) : StringValue()

    data object Empty : StringValue()

    class StringResource(@StringRes val resId: Int, vararg val args: Any) : StringValue()

    class PluralResource(@PluralsRes val resId: Int, val quantity: Int, vararg val args: Any) :
        StringValue()

    fun asString(context: Context?): String {
        return when (this) {
            is Empty -> ""
            is DynamicString -> value
            is StringResource -> {
                val stringArgs =
                    args
                        .map { arg ->
                            when (arg) {
                                is Int -> context?.getString(arg) ?: arg.toString()
                                else -> arg
                            }
                        }
                        .toTypedArray()
                context ?: return ""
                try {
                    context.getString(resId, *stringArgs)
                } catch (e: IllegalFormatException) {
                    // Show unformatted instead of crash
                    log.e(e) {
                        "Bad format arguments for ${context.resources.getResourceName(resId)}"
                    }
                    context.getString(resId)
                }
            }
            is PluralResource -> {
                context ?: return ""
                try {
                    context.resources.getQuantityString(resId, quantity, *args)
                } catch (e: IllegalFormatException) {
                    log.e(e) {
                        "Bad format arguments for ${context.resources.getResourceName(resId)}"
                    }
                    context.resources.getQuantityString(resId, quantity)
                }
            }
        }
    }
}
