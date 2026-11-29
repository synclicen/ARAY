import type {
  CameraProvider,
  CameraInfo,
  CameraCapability,
  CaptureOptions,
  CaptureResult
} from './CameraProvider'

/**
 * DirectDslrProvider — Electron-side stub for Direct USB DSLR (PTP protocol).
 *
 * v4.8.0 — Direct USB DSLR feature.
 *
 * STATUS: STUB — Direct USB DSLR is currently Android-only.
 *
 * On Android, the PTPCameraNative Capacitor plugin uses Android's USB Host API
 * to talk PTP (USB Image class 6) directly to the DSLR. Windows has different
 * drivers and DLL access patterns; a full Electron implementation would require
 * either:
 *   - node-usb (libusb bindings) + a JS PTP protocol implementation, OR
 *   - shelling out to gphoto2 CLI (if installed), OR
 *   - Using Windows Image Acquisition (WIA) COM API via a native addon.
 *
 * For now: this provider returns an empty list. Users on Electron (Windows) who
 * want to use a DSLR should select "USB Capture Card" in Settings — that uses the
 * UVC pipeline (HDMI → USB capture card) which works on Windows out of the box
 * via getUserMedia.
 *
 * The provider is registered so the camera registry knows it exists, and so the
 * `camera.list` IPC doesn't throw when 'ptp_dslr' is requested.
 *
 * Future Phase 2 work: implement using `usb` (https://www.npmjs.com/package/usb)
 * npm package which has libusb bindings, and implement PTP container protocol
 * in TypeScript (similar to the Java plugin, but in Node).
 */
export class DirectDslrProvider implements CameraProvider {
  readonly name = 'ptp_dslr'

  private stubCapabilities: CameraCapability = {
    resolution: true,
    iso: false,
    shutter_speed: false,
    aperture: false,
    white_balance: false,
    focus: false,
    flash: false,
    live_view: false
  }

  async listCameras(): Promise<CameraInfo[]> {
    // Phase 2: enumerate via libusb (node-usb) for USB class 6 devices.
    // For now, return empty — renderer falls back to "USB Capture Card" guidance.
    return []
  }

  async connect(_deviceId: string): Promise<boolean> {
    // Phase 2: implement PTP OpenSession via libusb.
    return false
  }

  async disconnect(): Promise<void> {
    // Phase 2: implement PTP CloseSession.
  }

  async getCapabilities(_deviceId: string): Promise<CameraCapability> {
    return this.stubCapabilities
  }

  async capture(_options: CaptureOptions): Promise<CaptureResult> {
    throw new Error(
      'Direct USB DSLR capture is not yet implemented on Electron (Windows). ' +
      'Use "USB Capture Card" in Settings, or use the ARAY Android app for direct USB DSLR.'
    )
  }
}

export const directDslrProvider = new DirectDslrProvider()
