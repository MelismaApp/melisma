package com.melisma.app.media

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper

/**
 * What the music is heard through, by name, so that each pair of headphones can have its own offset.
 *
 * Needs no permission: the name of a connected device is public, only its address is not.
 */
class AudioOutputs(context: Context, private val onChange: (String) -> Unit) {

    private val audio = context.getSystemService(AudioManager::class.java)

    fun start() {
        val manager = audio ?: return
        manager.registerAudioDeviceCallback(
            object : AudioDeviceCallback() {
                override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>?) = refresh()
                override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>?) = refresh()
            },
            Handler(Looper.getMainLooper()),
        )
        refresh()
    }

    /** Asked again as playback starts too: moving between two connected devices says nothing. */
    fun refresh() {
        val manager = audio ?: return
        val device = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                manager.getAudioDevicesForAttributes(MUSIC).firstOrNull()
            } else {
                manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).maxByOrNull { preference(it.type) }
            }
        }.getOrNull()
        onChange(device?.let { outputName(it.type, it.productName?.toString()) } ?: SPEAKER)
    }

    companion object {
        /** This device's own speaker. */
        const val SPEAKER = "speaker"

        private val MUSIC by lazy {
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
        }

        private val BLUETOOTH = setOf(
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_HEARING_AID,
            AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER,
        )
        private val USB = setOf(AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET)
        private val WIRED = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_LINE_ANALOG,
        )
        private val HDMI = setOf(AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_HDMI_ARC, AudioDeviceInfo.TYPE_HDMI_EARC)

        /** Before Android 13 nothing says which is in use, but this is the order Android picks in. */
        private fun preference(type: Int): Int = when (type) {
            in BLUETOOTH -> 4
            in WIRED -> 3
            in USB -> 2
            in HDMI -> 1
            else -> 0
        }

        /** A wired pair goes by the phone's own name, and so would the speaker, so those are said plainly. */
        internal fun outputName(type: Int, product: String?): String {
            val name = product?.trim()?.takeIf { it.isNotEmpty() }
            return when (type) {
                in BLUETOOTH -> name ?: "Bluetooth"
                in USB -> name ?: "USB audio"
                in WIRED -> "Wired headphones"
                in HDMI -> "HDMI"
                else -> SPEAKER
            }
        }
    }
}
