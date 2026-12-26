package com.zaneschepke.wireguardautotunnel.ui.screens.tunnels.splittunnel.state

private val packageNameRegex = "[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+".toRegex()

/** Package names in [text], separated by new lines, commas, semicolons or spaces */
fun parsePackageNames(text: String): List<String> =
    text.split("[\\s,;]+".toRegex()).filter { packageNameRegex.matches(it) }.distinct()

/** One package name per line, the format other apps share app lists in */
fun formatPackageNames(packages: Collection<String>): String = packages.sorted().joinToString("\n")
