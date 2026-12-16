package com.isotjs.gainly.usb

/** Small JNI bridge for the one USB ioctl that Android does not expose. */
internal object NativeUsb {

    private val loaded: Boolean = try {
        System.loadLibrary("gainly")
        true
    } catch (_: UnsatisfiedLinkError) {
        false
    }

    /** Returns true when the kernel re-bound the audio driver. */
    fun reset(fileDescriptor: Int): Boolean {
        if (!loaded) return false
        return try {
            nativeReset(fileDescriptor) == 0
        } catch (_: Throwable) {
            false
        }
    }

    @JvmStatic
    private external fun nativeReset(fileDescriptor: Int): Int
}
