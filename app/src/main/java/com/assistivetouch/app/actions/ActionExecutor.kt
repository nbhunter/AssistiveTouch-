package com.assistivetouch.app.actions

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import com.assistivetouch.app.R
import com.assistivetouch.app.service.AssistiveAccessibilityService
import com.assistivetouch.app.util.Ui

/**
 * Executes one [ActionItem]. Global actions (Home, Back, …) require the
 * accessibility service; everything else works with normal permissions.
 */
object ActionExecutor {

    fun execute(context: Context, item: ActionItem): Boolean {
        if (Build.VERSION.SDK_INT < item.minApi) {
            Ui.toast(context, R.string.toast_action_unavailable)
            return false
        }

        return when (item) {
            ActionItem.HOME -> global(context, AccessibilityService.GLOBAL_ACTION_HOME)
            ActionItem.BACK -> global(context, AccessibilityService.GLOBAL_ACTION_BACK)
            ActionItem.RECENTS -> global(context, AccessibilityService.GLOBAL_ACTION_RECENTS)
            ActionItem.NOTIFICATIONS -> global(context, AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
            ActionItem.QUICK_SETTINGS -> global(context, AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
            ActionItem.LOCK -> global(context, AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
            ActionItem.SCREENSHOT -> global(context, AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
            ActionItem.VOLUME_UP -> volume(context, AudioManager.ADJUST_RAISE)
            ActionItem.VOLUME_DOWN -> volume(context, AudioManager.ADJUST_LOWER)
            ActionItem.MUTE -> toggleMute(context)
            ActionItem.AI -> launchAssistant(context)
            ActionItem.TORCH -> toggleTorch(context)
        }
    }

    /**
     * Open the device's configured AI assistant (Gemini, Google Assistant,
     * Bixby, …). Research: `Intent.ACTION_ASSIST` is the standard
     * system-assist route every assistant role-holder handles;
     * `ACTION_VOICE_COMMAND` is the headset-style fallback.
     */
    private fun launchAssistant(context: Context): Boolean {
        val attempts = listOf(
            Intent(Intent.ACTION_ASSIST),
            Intent(Intent.ACTION_VOICE_COMMAND),
        )
        for (base in attempts) {
            try {
                val intent = base.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (context.packageManager.resolveActivity(intent, 0) != null) {
                    context.startActivity(intent)
                    return true
                }
            } catch (_: Throwable) {
                // try the next route
            }
        }
        Ui.toast(context, R.string.toast_no_assistant)
        return false
    }

    // ------------------------------------------------------------ flashlight

    private var torchRegistered = false
    private var torchCameraId: String? = null

    @Volatile
    private var torchOn = false

    /**
     * Register the system torch callback once (service start) so the toggle
     * always knows the real state — other apps can flip the flashlight too.
     *
     * Research: `CameraManager.setTorchMode()` needs **no permission** on
     * API 23+ (the FLASHLIGHT permission is unenforced; CAMERA is only for
     * `openCamera`). Our minSdk is 26, so the torch is permission-free.
     */
    fun initTorch(context: Context) {
        if (torchRegistered) return
        try {
            val cameraManager = context.getSystemService(android.hardware.camera2.CameraManager::class.java)
                ?: return
            for (id in cameraManager.cameraIdList) {
                val hasFlash = cameraManager.getCameraCharacteristics(id)
                    .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) ?: false
                if (hasFlash && torchCameraId == null) {
                    torchCameraId = id
                }
            }
            cameraManager.registerTorchCallback(
                object : android.hardware.camera2.CameraManager.TorchCallback() {
                    override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                        torchOn = enabled
                    }

                    override fun onTorchModeUnavailable(cameraId: String) {
                        torchOn = false
                    }
                },
                android.os.Handler(android.os.Looper.getMainLooper()),
            )
            torchRegistered = true
        } catch (_: Throwable) {
            torchRegistered = false
        }
    }

    /** Toggle the flashlight. No permission required (see [initTorch]). */
    private fun toggleTorch(context: Context): Boolean {
        return try {
            val cameraManager = context.getSystemService(android.hardware.camera2.CameraManager::class.java)
                ?: return false
            if (!torchRegistered) initTorch(context)
            val id = torchCameraId
                ?: cameraManager.cameraIdList.firstOrNull {
                    cameraManager.getCameraCharacteristics(it)
                        .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                }
            if (id == null) {
                Ui.toast(context, R.string.toast_no_flash)
                return false
            }
            torchCameraId = id
            val target = !torchOn
            cameraManager.setTorchMode(id, target)
            torchOn = target // optimistic; the callback confirms
            Ui.toast(context, if (target) R.string.toast_torch_on else R.string.toast_torch_off)
            true
        } catch (_: Throwable) {
            Ui.toast(context, R.string.toast_torch_fail)
            false
        }
    }

    /** Turn the flashlight off when the service goes away (good citizenship). */
    fun extinguishTorch(context: Context) {
        try {
            val id = torchCameraId ?: return
            if (!torchOn) return
            context.getSystemService(android.hardware.camera2.CameraManager::class.java)
                ?.setTorchMode(id, false)
            torchOn = false
        } catch (_: Throwable) {
            // ignore
        }
    }

    /** Toggle the ringer between normal and vibrate (iOS-style mute). */
    private fun toggleMute(context: Context): Boolean {
        return try {
            val audio = context.getSystemService(AudioManager::class.java) ?: return false
            if (audio.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
                audio.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                Ui.toast(context, R.string.toast_muted)
            } else {
                audio.ringerMode = AudioManager.RINGER_MODE_NORMAL
                Ui.toast(context, R.string.toast_ringer_on)
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun global(context: Context, action: Int): Boolean {
        val service = AssistiveAccessibilityService.instance
        if (service == null) {
            Ui.toast(context, R.string.toast_accessibility_needed)
            return false
        }
        return service.performGlobal(action)
    }

    private fun volume(context: Context, direction: Int): Boolean {
        return try {
            val audio = context.getSystemService(AudioManager::class.java) ?: return false
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
            true
        } catch (_: Throwable) {
            false
        }
    }

    /** Open the system accessibility settings so the user can flip our switch. */
    fun openAccessibilitySettings(context: Context) {
        try {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Throwable) {
            // Some OEMs block the deep link; ignore.
        }
    }
}
