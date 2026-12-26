package com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.splittunnel.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.ui.common.text.DescriptionText
import com.zaneschepke.wireguardautotunnel.ui.state.AppliedSplitApps
import com.zaneschepke.wireguardautotunnel.ui.state.MultihopSplitNote
import com.zaneschepke.wireguardautotunnel.ui.state.SplitAppListSummary

@Composable
fun splitAppsLabel(summary: SplitAppListSummary): String {
    return when (summary) {
        is SplitAppListSummary.Tunneled ->
            pluralStringResource(R.plurals.apps_tunneled, summary.count, summary.count)
        is SplitAppListSummary.Bypassed ->
            pluralStringResource(R.plurals.apps_bypassed, summary.count, summary.count)
        SplitAppListSummary.AllTunneled -> stringResource(R.string.all_apps_tunneled)
    }
}

@Composable
fun multihopSplitLabel(note: MultihopSplitNote): String {
    return when (note) {
        is MultihopSplitNote.EntryBypassesMore ->
            pluralStringResource(
                R.plurals.multihop_entry_bypasses_more,
                note.count,
                note.count,
                note.entryName,
            )
        is MultihopSplitNote.EntryBypassesSelected ->
            pluralStringResource(
                R.plurals.multihop_entry_bypasses_selected,
                note.count,
                note.count,
                note.entryName,
            )
        is MultihopSplitNote.EntryTunneledIgnored ->
            stringResource(R.string.multihop_entry_includes_ignored, note.entryName)
        is MultihopSplitNote.NoAppsLeft ->
            stringResource(R.string.multihop_no_apps_left, note.entryName)
    }
}

@Composable
fun MultihopSplitText(note: MultihopSplitNote, modifier: Modifier = Modifier) {
    val label = multihopSplitLabel(note)
    if (note is MultihopSplitNote.NoAppsLeft) {
        Text(
            label,
            style =
                MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.error),
            modifier = modifier,
        )
    } else {
        DescriptionText(label, modifier = modifier)
    }
}

@Composable
fun SplitAppsDescription(applied: AppliedSplitApps) {
    val label = splitAppsLabel(applied.summary)
    val text =
        if (applied.managedGlobally) {
            stringResource(R.string.managed_globally_detail, label)
        } else {
            label
        }
    val note = applied.multihopNote
    if (note == null) {
        DescriptionText(text)
        return
    }
    Column {
        DescriptionText(text)
        MultihopSplitText(note)
    }
}
