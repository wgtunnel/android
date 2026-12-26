package com.zaneschepke.wireguardautotunnel.screenshots

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.annotation.StringRes
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.zaneschepke.wireguardautotunnel.MainActivity
import com.zaneschepke.wireguardautotunnel.R
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Captures store screenshots of the real app, seeded with [DemoData]. Skipped unless run with the
 * `screenshots=true` instrumentation argument, see scripts/screenshots.sh.
 */
@RunWith(AndroidJUnit4::class)
class ScreenshotTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context = instrumentation.targetContext
    private val packageName = context.packageName
    private val isTv = context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    private val outDir = File(context.getExternalFilesDir(null), "screenshots")

    @Before
    fun setUp() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("screenshots") == "true")
        outDir.deleteRecursively()
        outDir.mkdirs()
        grantPermissions()
        startDemoMode()
        shell("cmd uimode night yes")
        shell("cmd location set-location-enabled true")
        if (isTv) hideLauncherNotifications()
        runBlocking { DemoData.seed() }
    }

    @After
    fun tearDown() {
        shell("am broadcast -a com.android.systemui.demo -e command exit")
        shell("cmd uimode night no")
        if (isTv) shell("cmd notification set_dnd off")
    }

    @Test
    fun capture() {
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor(By.text(DemoData.SHOWN_TUNNEL))
            // Shows the D-pad focus ring on TV, only here as it scrolls longer screens
            if (isTv) device.pressDPadDown()
            capture("1_tunnels")

            click(By.text(DemoData.SHOWN_TUNNEL))
            waitFor(text(R.string.view_configuration))
            capture("2_tunnel_settings")

            if (!isTv) {
                click(text(R.string.view_configuration))
                capture("3_config")
                device.pressBack()

                click(text(R.string.splt_tunneling))
                capture("5_split_tunneling")
                device.pressBack()
            }
            device.pressBack()

            click(By.desc(string(R.string.auto_tunnel)))
            // Not through the Start button, the TV screen hides it from UiAutomator lookups
            runBlocking { DemoData.startAutoTunnel() }
            capture(if (isTv) "3_auto_tunnel" else "4_auto_tunnel")

            click(By.desc(string(R.string.settings)))
            capture(if (isTv) "4_settings" else "6_settings")
        }
    }

    private fun capture(name: String) {
        device.waitForIdle()
        // Lets animations and the first data load settle
        Thread.sleep(SETTLE_MS)
        val file = File(outDir, "$name.png")
        check(device.takeScreenshot(file)) { "Screenshot $name failed" }
    }

    private fun click(selector: BySelector) {
        waitFor(selector).click()
        device.waitForIdle()
    }

    private fun waitFor(selector: BySelector): UiObject2 =
        device.wait(Until.findObject(selector), TIMEOUT)
            ?: run {
                device.takeScreenshot(File(outDir, "failure.png"))
                device.dumpWindowHierarchy(File(outDir, "failure.xml"))
                error("Not found: $selector")
            }

    private fun text(@StringRes id: Int): BySelector = By.text(string(id))

    private fun string(@StringRes id: Int): String = context.getString(id)

    private fun grantPermissions() {
        buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            add(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
                add(Manifest.permission.ACCESS_LOCAL_NETWORK)
            }
        }
            .forEach {
                runCatching { instrumentation.uiAutomation.grantRuntimePermission(packageName, it) }
            }
    }

    private fun startDemoMode() {
        shell("settings put global sysui_demo_allowed 1")
        val demo = "am broadcast -a com.android.systemui.demo -e command"
        shell("$demo enter")
        shell("$demo clock -e hhmm 1200")
        shell("$demo battery -e level 100 -e plugged false")
        shell("$demo network -e wifi show -e level 4 -e fully true")
        shell("$demo network -e mobile hide")
        shell("$demo notifications -e visible false")
    }

    /**
     * The TV launcher posts tutorial notifications after boot that pop up over the app. Snoozing
     * removes those already showing, Do Not Disturb keeps new ones from popping up.
     */
    private fun hideLauncherNotifications() {
        shell("cmd notification set_dnd on")
        Regex("""key=(0\|$TV_LAUNCHER\|.+?): Notification\(""")
            .findAll(shell("dumpsys notification --noredact"))
            .map { it.groupValues[1] }
            .toSet()
            .forEach { shell("cmd notification snooze --for $DAY_MS $it") }
    }

    private fun shell(command: String): String {
        val fd = instrumentation.uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(fd).use { it.readBytes().decodeToString() }
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val SETTLE_MS = 1_500L
        const val TV_LAUNCHER = "com.google.android.tvlauncher"
        const val DAY_MS = 86_400_000L
    }
}
