package com.airmic.app.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class OutputDeviceType {
    BLUETOOTH_A2DP,
    WIRED_OR_USB,
    PHONE_SPEAKER,
    UNKNOWN
}

data class OutputDeviceState(
    val type: OutputDeviceType = OutputDeviceType.UNKNOWN,
    val name: String = "Checking audio output...",
    val isExternalSpeaker: Boolean = false,
    val isBluetoothScoPresent: Boolean = false
)

/**
 * Monitors connected audio output devices using [AudioDeviceCallback] and classifies
 * whether audio will play through Bluetooth A2DP, wired/USB AUX, or the phone speaker.
 */
class OutputDeviceMonitor(context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(OutputDeviceState())
    val state: StateFlow<OutputDeviceState> = _state.asStateFlow()

    private var onDevicesChangedListener: (() -> Unit)? = null
    private var isRegistered = false

    private val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refresh()
            onDevicesChangedListener?.invoke()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refresh()
            onDevicesChangedListener?.invoke()
        }
    }

    fun start(onDevicesChanged: (() -> Unit)? = null) {
        onDevicesChangedListener = onDevicesChanged
        if (!isRegistered) {
            audioManager.registerAudioDeviceCallback(callback, mainHandler)
            isRegistered = true
        }
        refresh()
    }

    fun stop() {
        if (isRegistered) {
            audioManager.unregisterAudioDeviceCallback(callback)
            isRegistered = false
        }
        onDevicesChangedListener = null
    }

    fun refresh() {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val a2dp = outputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP }
        val bleAudio = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            outputs.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                    it.type == AudioDeviceInfo.TYPE_BLE_BROADCAST
            }
        } else {
            null
        }
        val wired = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_LINE_ANALOG ||
                it.type == AudioDeviceInfo.TYPE_LINE_DIGITAL ||
                it.type == AudioDeviceInfo.TYPE_AUX_LINE ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                it.type == AudioDeviceInfo.TYPE_USB_ACCESSORY
        }
        val hasSco = outputs.any { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO }

        val newState = when {
            a2dp != null -> OutputDeviceState(
                type = OutputDeviceType.BLUETOOTH_A2DP,
                name = a2dp.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Bluetooth Speaker",
                isExternalSpeaker = true,
                isBluetoothScoPresent = hasSco
            )
            bleAudio != null -> OutputDeviceState(
                type = OutputDeviceType.BLUETOOTH_A2DP,
                name = bleAudio.productName?.toString()?.takeIf { it.isNotBlank() } ?: "LE Audio Speaker",
                isExternalSpeaker = true,
                isBluetoothScoPresent = hasSco
            )
            wired != null -> OutputDeviceState(
                type = OutputDeviceType.WIRED_OR_USB,
                name = wired.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Wired / AUX Output",
                isExternalSpeaker = true,
                isBluetoothScoPresent = hasSco
            )
            else -> OutputDeviceState(
                type = OutputDeviceType.PHONE_SPEAKER,
                name = "Phone Speaker",
                isExternalSpeaker = false,
                isBluetoothScoPresent = hasSco
            )
        }

        _state.value = newState
    }

    companion object {
        /**
         * Selects the preferred high-quality output device (Bluetooth A2DP first,
         * never Bluetooth SCO/HFP).
         */
        fun findPreferredA2dpOutput(audioManager: AudioManager): AudioDeviceInfo? {
            val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            return outputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP }
                ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    outputs.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                            it.type == AudioDeviceInfo.TYPE_BLE_BROADCAST ||
                            it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                    }
                } else {
                    null
                }
                ?: outputs.firstOrNull {
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                        it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                        it.type == AudioDeviceInfo.TYPE_LINE_ANALOG ||
                        it.type == AudioDeviceInfo.TYPE_AUX_LINE ||
                        it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                        it.type == AudioDeviceInfo.TYPE_USB_HEADSET
                }
        }

        /**
         * Selects the phone's built-in microphone so Android doesn't switch to a
         * Bluetooth headset/speaker HFP mic.
         */
        fun findBuiltInMic(audioManager: AudioManager): AudioDeviceInfo? {
            val inputs = audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
            return inputs.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_MIC }
        }
    }
}
