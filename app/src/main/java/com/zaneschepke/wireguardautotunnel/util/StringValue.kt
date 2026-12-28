package com.zaneschepke.wireguardautotunnel.util

import android.content.Context
import android.icu.text.ListFormatter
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

    /** [parts] as a list in the user's language */
    data class Joined(val parts: List<StringValue>) : StringValue()

    fun asString(context: Context?): String {
        return when (this) {
            is Empty -> ""
            is DynamicString -> value
            is Joined -> ListFormatter.getInstance().format(parts.map { it.asString(context) })
            is StringResource -> {
                val stringArgs =
                    args
                        .map { arg ->
                            when (arg) {
                                is Int -> context?.getString(arg) ?: arg.toString()
                                is StringValue -> arg.asString(context)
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
