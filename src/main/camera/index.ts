import type { CameraProvider } from './CameraProvider'
import { webcamProvider } from './WebcamProvider'
import { directDslrProvider } from './DirectDslrProvider'

/**
 * Camera provider registry.
 * v4.8.0: 'ptp_dslr' registered as stub on Electron — full impl arrives in Phase 2
 * (libusb bindings + PTP protocol in TypeScript). On Android, PTPCameraNativePlugin
 * handles direct USB DSLR access via Android USB Host API.
 */
const providers = new Map<string, CameraProvider>()
providers.set('webcam', webcamProvider)
providers.set('builtin', webcamProvider)              // alias for camera_source='builtin'
providers.set('uvc_capture_card', webcamProvider)     // UVC handled in renderer; main-side stub
providers.set('ptp_dslr', directDslrProvider)

export function getCameraProvider(name = 'webcam'): CameraProvider {
  const provider = providers.get(name)
  if (!provider) {
    throw new Error(`Camera provider not found: ${name}`)
  }
  return provider
}

export function listCameraProviders(): string[] {
  return Array.from(providers.keys())
}

export { webcamProvider, directDslrProvider }
export * from './CameraProvider'
