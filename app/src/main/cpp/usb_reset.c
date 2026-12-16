#include <jni.h>
#include <errno.h>
#include <sys/ioctl.h>
#include <linux/usbdevice_fs.h>

/*
 * Rebinds the kernel audio driver after Gainly detaches it.
 *
 * Android's public USB API can claim an interface with force = true, which
 * detaches snd-usb-audio. Releasing the interface does not bind the driver
 * again, so the DAC stays silent until USBDEVFS_RESET makes the kernel
 * re-probe the device. There is no public Java API for this ioctl.
 */
JNIEXPORT jint JNICALL
Java_com_isotjs_gainly_usb_NativeUsb_nativeReset(JNIEnv *env, jclass clazz, jint fd) {
    (void) env;
    (void) clazz;
    if (ioctl(fd, USBDEVFS_RESET, 0) < 0) {
        return -errno;
    }
    return 0;
}
