import { useEffect, useRef, useState, useCallback } from 'react'
import { useNavigate } from 'react-router-dom'
import { motion, AnimatePresence } from 'framer-motion'
import {
  Camera,
  RefreshCw,
  Check,
  X,
  ChevronLeft,
  Printer,
  Share2,
  RotateCcw,
  Sparkles,
  AlertTriangle,
  Video,
  Image as ImageIcon,
  LayoutTemplate,
  Maximize2,
  SwitchCamera,
  FlipHorizontal,
  KeyRound,
  Hand
} from 'lucide-react'

// v4.7.43: Helper untuk akses Camera2Native plugin — via window.Capacitor.Plugins
// Plugin sudah ter-register via registerPlugin() di MainActivity onCreate
// Tidak perlu import @capacitor/core — akses langsung dari global Capacitor object
function getCamera2Native(): any {
  if (typeof window === 'undefined') return null
  const cap = (window as any).Capacitor
  if (!cap || !cap.Plugins) return null
  return cap.Plugins.Camera2Native || null
}

// v4.7.51: Helper untuk akses UVCCameraNative plugin — direct USB UVC device access.
// Camera2 API tidak bisa lihat semua UVC device (MacroSilicon capture card, dll).
// UVCCameraNative pakai libuvccamera untuk bypass Camera2 dan akses USB device langsung.
function getUVCCameraNative(): any {
  if (typeof window === 'undefined') return null
  const cap = (window as any).Capacitor
  if (!cap || !cap.Plugins) return null
  return cap.Plugins.UVCCameraNative || null
}

// v4.8.0: Helper for PTPCameraNative plugin — direct USB DSLR via PTP protocol.
// DSLR connected via USB cable (no capture card). Plugin uses Android USB Host API.
// Used when settings.camera_source === 'ptp_dslr'.
function getPTPCameraNative(): any {
  if (typeof window === 'undefined') return null
  const cap = (window as any).Capacitor
  if (!cap || !cap.Plugins) return null
  return cap.Plugins.PTPCameraNative || null
}

import { ArayButton, ArayBadge, ArayLogo } from '../components/ui'
import { useEventStore } from '../stores/events'
import { useMediaStore } from '../stores/media'
import { useSettingsStore } from '../stores/settings'
import { TEMPLATES, compositeTemplate, getCustomTemplates, compositeCustomTemplate } from '../services/templates'
import { VIDEO_TEMPLATES, drawMotionFrame } from '../services/video-templates'
import { PalmTrigger } from '../services/palm-trigger'

// Aspect ratio dimensions helper
const aspectDims: Record<string, { w: number; h: number }> = {
  '16:9': { w: 1280, h: 720 },
  '9:16': { w: 720, h: 1280 },
  '1:1': { w: 1080, h: 1080 },
  '4:3': { w: 1024, h: 768 }
}

// v4.7.7: Photo quality presets — apply scale + JPEG quality
// Estimasi ukuran file per foto (4-shot composite):
//   small:    640×480 max,  q=0.70, ~80KB/foto, ~320KB/composite
//   medium:   1280×720 max, q=0.82, ~250KB/foto, ~1MB/composite
//   high:     1920×1080 max,q=0.92, ~500KB/foto, ~2MB/composite
//   original: native res,   q=0.95, ~1MB/foto, ~4MB/composite
const QUALITY_PRESETS: Record<string, { scale: number; jpegQuality: number; label: string; estPerPhoto: string }> = {
  small:    { scale: 0.5,  jpegQuality: 0.70, label: 'Small (640×480, ~80KB/foto)',  estPerPhoto: '~80KB' },
  medium:   { scale: 0.75, jpegQuality: 0.82, label: 'Medium (1280×720, ~250KB/foto)', estPerPhoto: '~250KB' },
  high:     { scale: 1.0,  jpegQuality: 0.92, label: 'High (1920×1080, ~500KB/foto)', estPerPhoto: '~500KB' },
  original: { scale: 1.0,  jpegQuality: 0.95, label: 'Original (native res, ~1MB/foto)', estPerPhoto: '~1MB' }
}

function getQualityPreset(quality: string | undefined) {
  return QUALITY_PRESETS[quality || 'high'] || QUALITY_PRESETS.high
}


import type { ArayMedia } from '@shared/types'
import QRCode from 'qrcode'

type BoothPhase = 'greeting' | 'preview' | 'countdown' | 'flash' | 'review' | 'result' | 'error'
type BoothMode = 'photo' | 'video'

// ─── CINEMATIC FILTERS (5 styles) ───────────────────────────────
interface CameraFilter {
  id: string
  name: string
  css: string
  canvasFilter: string
}

const FILTERS: CameraFilter[] = [
  { id: 'original', name: 'Original', css: 'none', canvasFilter: 'none' },
  { id: 'purple-haze', name: 'Purple Haze', css: 'hue-rotate(270deg) saturate(1.4) contrast(1.15) brightness(1.05)', canvasFilter: 'hue-rotate(270deg) saturate(1.4) contrast(1.15) brightness(1.05)' },
  { id: 'vintage', name: 'Vintage', css: 'sepia(0.5) contrast(1.1) brightness(1.1) saturate(1.3)', canvasFilter: 'sepia(0.5) contrast(1.1) brightness(1.1) saturate(1.3)' },
  { id: 'noir', name: 'Noir B&W', css: 'grayscale(1) contrast(1.4) brightness(1.05)', canvasFilter: 'grayscale(1) contrast(1.4) brightness(1.05)' },
  { id: 'cool-blue', name: 'Cool Blue', css: 'hue-rotate(180deg) saturate(1.2) contrast(1.1) brightness(0.95)', canvasFilter: 'hue-rotate(180deg) saturate(1.2) contrast(1.1) brightness(0.95)' },
  { id: 'warm-sunset', name: 'Warm Sunset', css: 'sepia(0.3) saturate(1.6) hue-rotate(-10deg) brightness(1.1)', canvasFilter: 'sepia(0.3) saturate(1.6) hue-rotate(-10deg) brightness(1.1)' },
  { id: 'cinematic', name: 'Cinematic', css: 'contrast(1.15) saturate(1.1)', canvasFilter: 'contrast(1.15) saturate(1.1)' },
  { id: 'vintage-film', name: 'Vintage Film', css: 'sepia(0.4) contrast(1.1) saturate(1.3) brightness(1.05)', canvasFilter: 'sepia(0.4) contrast(1.1) saturate(1.3) brightness(1.05)' },
  { id: 'neon-pulse', name: 'Neon Pulse', css: 'hue-rotate(270deg) saturate(1.5) contrast(1.2) brightness(1.1)', canvasFilter: 'hue-rotate(270deg) saturate(1.5) contrast(1.2) brightness(1.1)' }
]

// Video templates defined in services/video-templates.ts

interface CapturedShot {
  shotNumber: number
  mediaId: string
  dataUrl: string
}

export function BoothPage() {
  const navigate = useNavigate()
  const videoRef = useRef<HTMLVideoElement>(null)
  const canvasRef = useRef<HTMLCanvasElement>(null)
  const streamRef = useRef<MediaStream | null>(null)
  // v4.7.51: Track apakah UVC (USB capture card) sedang aktif.
  // Saat true: preview di-render oleh native TextureView (di belakang WebView),
  // captureFrame() harus pakai UVCCameraNative.capturePhoto() (bukan <video> drawImage).
  const uvcActiveRef = useRef<boolean>(false)
  // v4.8.0: Track apakah PTP (Direct USB DSLR) sedang aktif.
  // Saat true: live view di-render dari event 'liveViewFrame' yang dikirim loop
  // native PTPCameraNativePlugin.startLiveView() (v5.1.0, paritas AlphaBooth).
  // captureFrame() pakai PTPCameraNative.capturePhoto().
  const ptpActiveRef = useRef<boolean>(false)
  // v4.8.0: Polling handle untuk PTP live view (setInterval id) — legacy fallback only.
  const ptpLiveViewTimerRef = useRef<any>(null)
  // v5.1.0: subscription handle for the native 'liveViewFrame' event.
  const ptpLiveViewSubRef = useRef<any>(null)
  // v5.1.0: subscription handle for the 'liveViewStatus' event.
  const ptpLiveViewStatusSubRef = useRef<any>(null)
  // v5.1.0: latest frame-drawing callback (kept in a ref so the native event
  // listener always draws with the latest mirror/filter settings).
  const drawPtpFrameRef = useRef<((base64: string) => void) | null>(null)
  drawPtpFrameRef.current = (base64: string) => {
    const canvas = canvasRef.current
    if (!canvas) return
    const img = new Image()
    img.onload = () => {
      try {
        // Match aspect ratio of canvas to live-view image to avoid stretch
        const w = img.width
        const h = img.height
        if (canvas.width !== w || canvas.height !== h) {
          canvas.width = w
          canvas.height = h
        }
        const ctx = canvas.getContext('2d')
        if (!ctx) return
        // Apply mirror if user wants (DSLR mirror is unusual, default off)
        if (mirror) { ctx.setTransform(-1, 0, 0, 1, w, 0) }
        else { ctx.setTransform(1, 0, 0, 1, 0, 0) }
        // Apply cinematic filter
        if (activeFilter.canvasFilter !== 'none') ctx.filter = activeFilter.canvasFilter
        ctx.drawImage(img, 0, 0, w, h)
        ctx.filter = 'none'
        ctx.setTransform(1, 0, 0, 1, 0, 0)
      } catch (e) { /* ignore draw errors */ }
    }
    img.onerror = () => { /* skip frame */ }
    img.src = `data:image/jpeg;base64,${base64}`
  }
  // v4.8.0: PTP live view state — {supported, enabled} dari getLiveViewFrame() terakhir.
  const [ptpLiveViewActive, setPtpLiveViewActive] = useState(false)
  // v4.7.56: Guard against startCamera re-entry. When settings change (aspect_ratio,
  // camera_device_id, etc), startCamera is recreated → greeting effect re-runs →
  // calls startCamera() again. For UVC, streamRef is always null so the old guard
  // didn't work. This ref prevents duplicate UVC open → native memory leak → OOM.
  const cameraStartingRef = useRef<boolean>(false)
  // v4.7.88: Shared capturePhoto lock — prevents concurrent capturePhoto calls
  // from palm trigger + hardware shutter monitor. Without this, native plugin
  // gets overwhelmed → frame drops → shutter detection fails (needs 2-3 presses).
  const captureLockRef = useRef<boolean>(false)
  const acquireCaptureLock = useCallback((): boolean => {
    if (captureLockRef.current) return false
    captureLockRef.current = true
    return true
  }, [])
  const releaseCaptureLock = useCallback(() => {
    captureLockRef.current = false
  }, [])
  // v4.7.61: Track if UVC preview is actually showing frames (not just opened).
  // UVC camera takes 1-3s to start streaming. During that time, TextureView is
  // blank. This state controls a "Camera starting..." overlay so user doesn't
  // see a blank/white screen.
  const [uvcPreviewReady, setUvcPreviewReady] = useState(false)
  const uvcPreviewReadyRef = useRef(false)

  const { events, loadEvents, activeEventId, setActiveEvent } = useEventStore()
  const { addMedia } = useMediaStore()
  const { settings } = useSettingsStore()

  const [phase, setPhase] = useState<BoothPhase>('greeting')
  const [countdown, setCountdown] = useState<number>(0)
  const [capturedShots, setCapturedShots] = useState<CapturedShot[]>([])
  const [currentShot, setCurrentShot] = useState(1)
  const [error, setError] = useState<string | null>(null)
  const [lastFlash, setLastFlash] = useState(false)
  const [videoDevices, setVideoDevices] = useState<MediaDeviceInfo[]>([])
  const [showCameraSelector, setShowCameraSelector] = useState(false)  // v4.7.41: camera device selector
  const [selectedDeviceId, setSelectedDeviceId] = useState<string | null>(null)
  // v4.7.52: UVC active state — mirrors uvcActiveRef but triggers re-render.
  // When true, booth page backgrounds become transparent so the native TextureView
  // (behind WebView) shows through as live camera preview.
  const [uvcActive, setUvcActive] = useState(false)
  // v4.6.5: mirror initialized from settings (not hardcoded true).
  // Front camera (user) typically wants mirror=true, back camera wants false.
  // User can override at runtime via the mirror toggle in Booth UI; the override
  // is also persisted to settings so it survives app restarts.
  const [mirror, setMirror] = useState<boolean>(
    settings?.camera_mirror ?? (settings?.camera_facing !== 'environment')
  )
  // v4.6.5: helper to toggle mirror + persist ke settings
  const { updateSettings } = useSettingsStore()
  const toggleMirror = useCallback(() => {
    setMirror((prev) => {
      const next = !prev
      updateSettings({ camera_mirror: next })
      return next
    })
  }, [updateSettings])

  // v4.6.5: switchCamera dideklarasikan setelah startCamera/stopCamera (lihat bawah)
  // karena butuh keduanya di scope. Forward declaration via ref:
  const switchCameraRef = useRef<() => Promise<void>>(() => Promise.resolve())

  const [mode, setMode] = useState<BoothMode>('photo')
  const boothModeSetting = settings?.booth_mode || 'combined'
  const [activeFilterId, setActiveFilterId] = useState('original')
  const [activeFilterIdVideo, setActiveFilterIdVideo] = useState('original')
  // v4.7.58: Initialize aspectRatio from settings synchronously (not useEffect).
  // Previous bug: state initialized to '9:16' → startCamera called setAspectRatio
  // with {720, 1280} (portrait) even when user selected 16:9. useEffect ran later
  // but by then TextureView already had wrong ratio. First capture showed portrait,
  // then re-render finally applied correct ratio.
  const [aspectRatio, setAspectRatio] = useState<'16:9' | '9:16' | '1:1' | '4:3'>(
    (settings?.aspect_ratio as any) || '9:16'
  )
  const [aspectRatioVideo, setAspectRatioVideo] = useState<'16:9' | '9:16' | '1:1' | '4:3'>(
    (settings?.aspect_ratio_video as any) || (settings?.aspect_ratio as any) || '9:16'
  )
  const [selectedVideoTemplate, setSelectedVideoTemplate] = useState('plain')
  const [videoDuration, setVideoDuration] = useState(15)
  const [isRecording, setIsRecording] = useState(false)
  const [recordingTime, setRecordingTime] = useState(0)
  const [compositeUrl, setCompositeUrl] = useState<string | null>(null)
  const [compositing, setCompositing] = useState(false)
  const [compositeMediaId, setCompositeMediaId] = useState<string | null>(null)
  const [queueNumber, setQueueNumber] = useState<string>('...')  // v4.7.30: nomor antrean foto
  const [hidePalmTrigger, setHidePalmTrigger] = useState(false)  // v4.7.34: block palm UI saat video countdown
  const [palmProgress, setPalmProgress] = useState(0)  // 0.0-1.0 palm hold progress
  const [palmTriggerActive, setPalmTriggerActive] = useState(false)
  const [palmState, setPalmState] = useState<'none' | 'searching' | 'hand_detected' | 'confirmed' | 'triggered'>('none')
  const [palmStatus, setPalmStatus] = useState<'unloaded' | 'loading_scripts' | 'loading_model' | 'model_ready' | 'detecting' | 'stopped' | 'error'>('unloaded')
  const [palmError, setPalmError] = useState<string | null>(null)
  const [palmDebug, setPalmDebug] = useState<{
    handDetected: boolean
    landmarkCount: number
    openPalm: boolean
    fingerStatus: { finger: string; extended: boolean }[]
  } | null>(null)
  const palmTriggerRef = useRef<PalmTrigger | null>(null)
  // v4.1.3: Fullscreen booth mode — hide all UI except camera + palm overlay.
  // Toggle button di pojok kanan atas. Exit butuh password (configurable di Settings).
  const [fullscreenBooth, setFullscreenBooth] = useState(false)
  const [showPasswordModal, setShowPasswordModal] = useState(false)
  const [passwordInput, setPasswordInput] = useState('')
  const [passwordError, setPasswordError] = useState(false)
  // v4.2.1: Share QR modal — tampilkan QR code dari share_qr_link
  const [showQrModal, setShowQrModal] = useState(false)
  const [qrDataUrl, setQrDataUrl] = useState<string | null>(null)
  const mediaRecorderRef = useRef<MediaRecorder | null>(null)
  const recordedChunksRef = useRef<Blob[]>([])
  const recordingTimerRef = useRef<ReturnType<typeof setInterval> | null>(null)

  const activeEvent = events.find((e) => e.id === activeEventId) ?? events[0]
  const totalShots = settings?.booth_shot_count ?? 4
  const countdownSeconds = settings?.booth_countdown_seconds ?? 3
  const activeFilter = FILTERS.find(f => f.id === (mode === 'video' ? activeFilterIdVideo : activeFilterId)) || FILTERS[0]
  const currentAspectRatio = mode === 'video' ? aspectRatioVideo : aspectRatio

  // Refs to avoid stale closures in async recording callbacks
      const activeFilterRef = useRef(activeFilter)
  const mirrorRef = useRef(mirror)
      activeFilterRef.current = activeFilter
  mirrorRef.current = mirror

  // Palm trigger needs latest runCountdown (changes when currentShot/totalShots/mode change)
  // — without this ref, the trigger callback captures a stale runCountdown at the
  // moment the palm-trigger effect first runs (e.g., on entering preview for shot 1),
  // and never sees shot 2's countdown logic.
  // Declaration here; assignment lives further down (after runCountdown is defined).
  const runCountdownRef = useRef<() => void>(() => {})
  // v4.3.7: Ref for startRecording — dipakai palm trigger video mode
  const startRecordingRef = useRef<() => void>(() => {})

  useEffect(() => {
    if (events.length === 0) loadEvents()
    // Load booth settings from Settings page
    if (settings) {
      if (settings.camera_effect) setActiveFilterId(settings.camera_effect)
      if (settings.camera_effect_video) setActiveFilterIdVideo(settings.camera_effect_video)
      if (settings.aspect_ratio) setAspectRatio(settings.aspect_ratio as any)
      if (settings.aspect_ratio_video) setAspectRatioVideo(settings.aspect_ratio_video as any)
      if (settings.video_template) setSelectedVideoTemplate(settings.video_template)
    }
  }, [events.length, loadEvents, settings])

  const stopCamera = useCallback(() => {
    if (streamRef.current) {
      streamRef.current.getTracks().forEach((t) => t.stop())
      streamRef.current = null
    }
    // v4.7.37 P1: Clear video srcObject + onloadedmetadata handler
    if (videoRef.current) {
      videoRef.current.srcObject = null
      videoRef.current.onloadedmetadata = null
    }
    // v4.7.51: Close UVC camera + sembunyikan TextureView + remove body class
    if (uvcActiveRef.current) {
      const uvc = getUVCCameraNative()
      if (uvc) {
        try { uvc.hidePreview({}).catch(() => {}) } catch (e) {}
        try { uvc.closeCamera({}).catch(() => {}) } catch (e) {}
      }
      uvcActiveRef.current = false
      setUvcActive(false)
      // v4.7.61: Reset preview ready state
      uvcPreviewReadyRef.current = false
      setUvcPreviewReady(false)
      document.body.classList.remove('aray-uvc-active')
    }
    // v4.8.0: Close PTP DSLR session + stop live view poller
    if (ptpActiveRef.current) {
      // v5.1.0: stop the native live view loop + remove its event listener
      // BEFORE closing the session (order matters — no PTP calls after close).
      stopPtpLiveViewNative()
      const ptp = getPTPCameraNative()
      if (ptp) {
        try { ptp.closeCamera({}).catch(() => {}) } catch (e) {}
      }
      ptpActiveRef.current = false
      setPtpLiveViewActive(false)
    }
    // v4.7.56: Reset starting guard so next startCamera can proceed
    cameraStartingRef.current = false
  }, [])

  // v4.7.42: Enumerate cameras — pakai Camera2Native jika Android (support USB)
  const [nativeCameras, setNativeCameras] = useState<any[]>([])
  const [useNativeCamera2, setUseNativeCamera2] = useState(false)

  const enumerateCameras = useCallback(async () => {
    // v4.7.42: Coba Camera2Native dulu (support USB capture card)
    // v4.7.59: REVERTED v1.0.81 change that called UVC plugin here.
    // Calling uvcPlugin.enumerateCameras() frequently caused concurrent access
    // issues in the native plugin → crash. Camera2Native is safe to call.
    // USB cameras that aren't visible to Camera2Native will still work because
    // settings.camera_device_id is checked in startCamera (UVC path).
    const Camera2Native = getCamera2Native();
    if (Camera2Native) {
      try {
        console.log('[ARAY] Camera2Native plugin found — enumerating native cameras')
        const result = await Camera2Native.enumerateCameras()
        const cameras = result.cameras || []
        setNativeCameras(cameras)
        console.log('[ARAY] Camera2Native cameras:', cameras.length, cameras.map((c:any) => c.label))
        // Jika ada USB/external camera, tampilkan juga di videoDevices
        const mapped = cameras.map((c:any) => ({
          deviceId: c.id,
          label: c.label,
          kind: 'videoinput' as MediaDeviceKind
        }))
        setVideoDevices(mapped)
        return mapped
      } catch (e) {
        console.warn('[ARAY] Camera2Native enumerate failed, fallback to getUserMedia:', e)
      }
    }
    // Fallback: getUserMedia enumerate
    console.warn('[ARAY] Camera2Native plugin not found — falling back to getUserMedia')
    try {
      const devices = await navigator.mediaDevices.enumerateDevices()
      const videoInputs = devices.filter(d => d.kind === 'videoinput')
      setVideoDevices(videoInputs)
      console.log('[ARAY] getUserMedia cameras:', videoInputs.length)
      return videoInputs
    } catch (e) {
      console.error('[ARAY] enumerateDevices failed:', e)
      return []
    }
  }, [])

  // v5.1.0: PTP live view — NATIVE loop, 1:1 parity with AlphaBooth.
  // PTPCameraNativePlugin.startLiveView() runs the polling loop natively in ONE
  // thread (ioLock-serialized against capture, AlphaBooth delays 80/60/110/70/
  // 250/50/25ms) and pushes each decoded JPEG via 'liveViewFrame' events.
  // JS only listens + draws. The old JS poller (setInterval 100ms + async plugin
  // calls) ran CONCURRENT PTP transactions on Capacitor's thread pool →
  // interleaved USB bulk reads → corrupted stream → black live view.
  const startPtpLiveViewNative = useCallback((ptpPlugin: any) => {
    // Clean any previous subscription first
    try { ptpLiveViewSubRef.current?.remove?.() } catch {}
    ptpLiveViewSubRef.current = null
    try { ptpLiveViewStatusSubRef.current?.remove?.() } catch {}
    ptpLiveViewStatusSubRef.current = null
    if (typeof ptpPlugin.addListener !== 'function') {
      startPtpLiveViewPollerLegacy(ptpPlugin)
      return
    }
    try {
      ptpPlugin.addListener('liveViewFrame', (ev: any) => {
        if (!ptpActiveRef.current) return
        if (ev?.base64) {
          setPtpLiveViewActive(true)
          drawPtpFrameRef.current?.(ev.base64)
        }
      }).then((s: any) => { ptpLiveViewSubRef.current = s }).catch(() => {
        console.warn('[ARAY] liveViewFrame listener failed — legacy poller fallback')
        startPtpLiveViewPollerLegacy(ptpPlugin)
      })
    } catch {
      startPtpLiveViewPollerLegacy(ptpPlugin)
      return
    }
    // 'liveViewStatus' events carry AlphaBooth's exposure hints (errors/recovery)
    try {
      ptpPlugin.addListener('liveViewStatus', (ev: any) => {
        if (ev?.status) console.log('[ARAY] PTP live view status:', ev.status)
      }).then((s: any) => { ptpLiveViewStatusSubRef.current = s }).catch(() => {})
    } catch {}
    if (typeof ptpPlugin.startLiveView === 'function') {
      try {
        ptpPlugin.startLiveView({}).then((res: any) => {
          if (res?.ok === false) {
            // e.g. non-Sony / SDIO off — legacy JS poller handles Canon/Nikon paths
            console.log('[ARAY] Native live view not applicable:', res?.message)
            startPtpLiveViewPollerLegacy(ptpPlugin)
          } else {
            console.log('[ARAY] PTP native live view loop started:', res?.version || '')
          }
        }).catch((e: any) => {
          console.warn('[ARAY] startLiveView failed — legacy JS poller fallback:', e?.message)
          startPtpLiveViewPollerLegacy(ptpPlugin)
        })
      } catch {
        startPtpLiveViewPollerLegacy(ptpPlugin)
      }
    } else {
      // startLiveView method missing entirely (pre-v1.0.141 build)
      console.warn('[ARAY] startLiveView unavailable — legacy JS poller fallback')
      startPtpLiveViewPollerLegacy(ptpPlugin)
    }
  }, [])

  /** v5.1.0: stop the native live view loop + remove its listener. */
  const stopPtpLiveViewNative = useCallback(() => {
    try { ptpLiveViewSubRef.current?.remove?.() } catch {}
    ptpLiveViewSubRef.current = null
    try { ptpLiveViewStatusSubRef.current?.remove?.() } catch {}
    ptpLiveViewStatusSubRef.current = null
    if (ptpLiveViewTimerRef.current) {
      try { clearInterval(ptpLiveViewTimerRef.current) } catch {}
      ptpLiveViewTimerRef.current = null
    }
    const ptp = getPTPCameraNative()
    if (ptp) {
      try { ptp.stopLiveView({}).catch(() => {}) } catch (e) {}
    }
  }, [])

  // v1.0.140 and earlier: JS-interval poller — ONLY a fallback when the native
  // loop is unavailable. Kept for old APKs / non-Sony diagnostics.
  const startPtpLiveViewPollerLegacy = useCallback((ptpPlugin: any) => {
    // Clear any existing poller
    if (ptpLiveViewTimerRef.current) {
      try { clearInterval(ptpLiveViewTimerRef.current) } catch {}
      ptpLiveViewTimerRef.current = null
    }
    let consecutiveFailures = 0
    let firstFrame = true
    const poll = async () => {
      if (!ptpActiveRef.current) {
        // PTP session closed — stop poller
        if (ptpLiveViewTimerRef.current) {
          try { clearInterval(ptpLiveViewTimerRef.current) } catch {}
          ptpLiveViewTimerRef.current = null
        }
        return
      }
      try {
        const result: any = await ptpPlugin.getLiveViewFrame({})
        if (result?.ok && result?.base64) {
          consecutiveFailures = 0
          if (firstFrame || !ptpLiveViewActive) {
            firstFrame = false
            setPtpLiveViewActive(true)
          }
          // Draw onto canvas (use canvasRef if available, else create hidden canvas)
          const canvas = canvasRef.current
          if (canvas) {
            const img = new Image()
            img.onload = () => {
              try {
                // Match aspect ratio of canvas to live-view image to avoid stretch
                const w = img.width
                const h = img.height
                if (canvas.width !== w || canvas.height !== h) {
                  canvas.width = w
                  canvas.height = h
                }
                const ctx = canvas.getContext('2d')
                if (!ctx) return
                // Apply mirror if user wants (DSLR mirror is unusual, default off)
                if (mirror) { ctx.setTransform(-1, 0, 0, 1, w, 0) }
                else { ctx.setTransform(1, 0, 0, 1, 0, 0) }
                // Apply cinematic filter
                if (activeFilter.canvasFilter !== 'none') ctx.filter = activeFilter.canvasFilter
                ctx.drawImage(img, 0, 0, w, h)
                ctx.filter = 'none'
                ctx.setTransform(1, 0, 0, 1, 0, 0)
              } catch (e) { /* ignore draw errors */ }
            }
            img.onerror = () => { /* skip frame */ }
            img.src = `data:image/jpeg;base64,${result.base64}`
          }
        } else if (result?.supported === false) {
          // DSLR doesn't support live view (e.g., older models / some Sony cameras).
          // Stop poller gracefully — user operates in capture-only mode.
          console.log('[ARAY] PTP live view not supported — capture-only mode')
          if (ptpLiveViewTimerRef.current) {
            try { clearInterval(ptpLiveViewTimerRef.current) } catch {}
            ptpLiveViewTimerRef.current = null
          }
          setPtpLiveViewActive(false)
        } else if (result?.enabled === false) {
          // Live view supported but not enabled on camera — nudge user once.
          if (firstFrame) {
            firstFrame = false
            console.warn('[ARAY] PTP live view supported but disabled — turn on Live View in DSLR menu')
          }
          consecutiveFailures++
        } else {
          consecutiveFailures++
        }
        // If too many consecutive failures, pause poller (camera busy / disconnected)
        if (consecutiveFailures > 30) {
          console.warn('[ARAY] PTP live view: 30 consecutive failures — pausing poller')
          if (ptpLiveViewTimerRef.current) {
            try { clearInterval(ptpLiveViewTimerRef.current) } catch {}
            ptpLiveViewTimerRef.current = null
          }
          setPtpLiveViewActive(false)
        }
      } catch (e) {
        consecutiveFailures++
        // Don't log every error — too noisy
      }
    }
    // Initial poll immediately
    poll()
    // Then poll every 100ms (~10fps live view)
    ptpLiveViewTimerRef.current = setInterval(poll, 100)
  }, [mirror, activeFilter, ptpLiveViewActive])
  // Legacy alias kept for any older call sites.
  const startPtpLiveViewPoller = startPtpLiveViewPollerLegacy

  const startCamera = useCallback(async () => {
    // v4.7.56: CRITICAL — guard against re-entry.
    // When settings change (e.g. aspect_ratio), startCamera is recreated (it has
    // settings?.camera_device_id in deps). The greeting effect has [startCamera]
    // in its deps, so it re-runs → calls startCamera() AGAIN. For UVC,
    // streamRef.current is always null (no getUserMedia), so the old guard
    // `!streamRef.current` was always true → UVC re-opened every settings change
    // → native memory leak → OOM → phone restart.
    if (cameraStartingRef.current) {
      console.log('[ARAY] startCamera already in progress — skipping')
      return false
    }
    if (uvcActiveRef.current) {
      console.log('[ARAY] UVC camera already active — skipping startCamera')
      return true
    }
    // v4.8.0: PTP camera already active — skip startCamera
    if (ptpActiveRef.current) {
      console.log('[ARAY] PTP DSLR already active — skipping startCamera')
      return true
    }
    if (streamRef.current) {
      console.log('[ARAY] getUserMedia stream already active — skipping startCamera')
      return true
    }
    cameraStartingRef.current = true

    try {
      setError(null)
      // v4.7.56: The guards above already ensure streamRef.current and uvcActiveRef
      // are false/null at this point. No need to clean up here.
      uvcActiveRef.current = false
      // v4.8.0: Also reset PTP state on each startCamera cycle.
      ptpActiveRef.current = false
      setPtpLiveViewActive(false)

      // ─────────────────────────────────────────────────────────────
      // v4.8.0: PTP (Direct USB DSLR) routing — PRIORITAS PERTAMA jika camera_source='ptp_dslr'.
      // DSLR dihubungkan langsung via USB cable (PTP protocol, USB class 6).
      // Menggunakan PTPCameraNative plugin: openCamera → optional live view polling.
      // JANGAN jatuh ke getUserMedia — DSLR PTP tidak terlihat oleh WebView.
      // ─────────────────────────────────────────────────────────────
      if (settings?.camera_source === 'ptp_dslr') {
        const ptp = getPTPCameraNative()
        const targetId = settings?.camera_device_id
        if (!ptp) {
          setError(
            'Direct USB DSLR dipilih tapi plugin PTPCameraNative tidak tersedia.\n\n' +
            'Plugin hanya ada di ARAY Android v1.0.24+.\n' +
            'Pada Windows/Electron: buka Settings → Camera source → USB Capture Card.'
          )
          setPhase('error')
          return false
        }
        if (!targetId) {
          setError(
            'Belum ada DSLR yang dipilih.\n\n' +
            'Buka Settings → Camera source = "Direct USB DSLR" → tap "Scan & Pilih DSLR (USB)".'
          )
          setPhase('error')
          return false
        }
        console.log('[ARAY] PTP DSLR selected:', targetId, '→ opening PTP session')
        try { await ptp.initCamera({}) } catch (e) {
          console.warn('[ARAY] PTP initCamera (no-op if already):', e)
        }
        // Best-effort: ensure USB permission (plugin may have already prompted)
        try { await ptp.requestPermission({ deviceId: targetId }) } catch (e) {
          console.warn('[ARAY] PTP requestPermission (ignored if already granted):', e)
        }
        // Open PTP session — retry up to 3x
        let ptpOpenOk = false
        for (let attempt = 1; attempt <= 3; attempt++) {
          try {
            await ptp.openCamera({ deviceId: targetId })
            console.log(`[ARAY] PTP openCamera attempt ${attempt} OK`)
            ptpOpenOk = true
            break
          } catch (e: any) {
            console.warn(`[ARAY] PTP openCamera attempt ${attempt} failed:`, e)
            // Permission may have just been granted; give Android a beat
            await new Promise(r => setTimeout(r, 800))
          }
        }
        if (!ptpOpenOk) {
          // v4.8.1: Vendor-specific guidance — Sony A7 IV requires PC Remote USB mode.
          const isSony = targetId.includes(':1356-')
          const sonyHint = isSony
            ? '\n\nUntuk Sony (A7/A9/A1/ZV):\n' +
              '• Set USB Connection = "PC Remote" di kamera (Setup → USB Connection → PC Remote)\n' +
              '• Bukan MTP / Mass Storage — itu tidak akan jalan!\n' +
              '• Matikan Wi-Fi/NFC di kamera supaya USB PC Remote aktif\n' +
              '• Set "PC Remote Function Setting → Still Img. Save Dest: PC Only"\n' +
              '   agar foto terkirim ke HP, bukan hanya ke SD card'
            : ''
          setError(
            `Tidak bisa membuka sesi PTP dengan DSLR.\n\n` +
            `Device: ${targetId}\n\n` +
            `Kemungkinan:\n` +
            `1. Permission USB belum di-allow — cabut & coba lagi, approve dialog.\n` +
            `2. DSLR sedang sibuk (image review tampil, AF hunting) — tutup overlay info.\n` +
            `3. Aplikasi lain sedang pegang USB (Camera Connect, Imaging Edge) — tutup dulu.\n` +
            `4. DSLR di mode Mass Storage — ganti ke PTP / "PC Remote" di menu USB.` +
            sonyHint
          )
          setPhase('error')
          return false
        }
        ptpActiveRef.current = true
        console.log('[ARAY] PTP session active — starting native live view loop')
        // v5.1.0: start the NATIVE live view loop (AlphaBooth parity — one
        // sequential loop inside the plugin, frames delivered via events).
        startPtpLiveViewNative(ptp)
        return true
      }

      // ─────────────────────────────────────────────────────────────
      // v4.7.52: UVC camera detection — PRIORITAS PERTAMA.
      // Jika settings.camera_device_id cocok dengan UVC device (dari UVCCameraNative.enumerateCameras),
      // pakai UVCCameraNative.openCamera(). JANGAN pernah jatuh ke getUserMedia — itu akan throw
      // OverconstrainedError karena WebView tidak bisa lihat UVC device.
      //
      // CRITICAL FIX (v1.0.74): Kalau UVC detection/open gagal sama sekali, TETAP jangan jatuh ke
      // getUserMedia — kasih error jelas. User sudah pilih UVC, getUserMedia pasti fail.
      // ─────────────────────────────────────────────────────────────
      const uvcPlugin = getUVCCameraNative()
      if (uvcPlugin && settings?.camera_device_id) {
        console.log('[ARAY] UVC camera_device_id set:', settings.camera_device_id, '→ using UVC path')
        // Pastikan USBMonitor ter-register (no-op if already registered)
        try { await uvcPlugin.initCamera({}) } catch (e) {
          console.warn('[ARAY] UVC initCamera failed (might already be init):', e)
        }

        // v4.7.52: Retry enumerate up to 3x dengan 1s delay — USB stack butuh waktu
        let uvcCams: Array<{ id: string; label: string }> = []
        for (let attempt = 1; attempt <= 3; attempt++) {
          try {
            const enumResult = await uvcPlugin.enumerateCameras()
            uvcCams = (enumResult.cameras || []).map((c: any) => ({
              id: String(c.id ?? c.deviceName ?? ''),
              label: String(c.label ?? c.id ?? 'USB Camera')
            }))
            console.log(`[ARAY] UVC enumerate attempt ${attempt}:`, uvcCams.length, uvcCams)
            if (uvcCams.length > 0) break
          } catch (e) {
            console.warn(`[ARAY] UVC enumerate attempt ${attempt} failed:`, e)
          }
          await new Promise(r => setTimeout(r, 1000))
        }

        if (uvcCams.length === 0) {
          // UVC camera_device_id diset tapi enumerate return 0 — device dicabut atau
          // USBMonitor gagal register. JANGAN jatuh ke getUserMedia (pasti fail).
          setError(
            `Kamera USB (${settings.camera_device_id}) tidak terdeteksi.\n\n` +
            `Kemungkinan:\n` +
            `1. Capture card dicabut — colok kembali lalu retry.\n` +
            `2. Kamera DSLR menyala tapi capture card belum dapat power — cek kabel OTG.\n` +
            `3. Permission USB belum diberikan — buka Settings → Scan & Pilih USB Camera lagi.\n\n` +
            `Tip: Setelah retry, jika tetap gagal, cabut-colok capture card dan scan ulang di Settings.`
          )
          setPhase('error')
          return false
        }

        const targetUvc = uvcCams.find((c) => c.id === settings.camera_device_id)
        if (!targetUvc) {
          // Device id tidak match list — mungkin device dicabut dan device lain dicolok
          setError(
            `Device ID tidak match.\n\n` +
            `Tersimpan: ${settings.camera_device_id}\n` +
            `Tersedia: ${uvcCams.map(c => c.id).join(', ')}\n\n` +
            `Buka Settings → pilih ulang kamera USB dari dropdown.`
          )
          setPhase('error')
          return false
        }

        console.log('[ARAY] Opening UVC camera:', targetUvc.label, '→', targetUvc.id)
        // Close getUserMedia stream dulu (kalau ada yang masih hidup)
        const oldStream = streamRef.current as MediaStream | null
        if (oldStream) {
          oldStream.getTracks().forEach((t: MediaStreamTrack) => t.stop())
          streamRef.current = null
        }
        if (videoRef.current) videoRef.current.srcObject = null

        // Open UVC device via native plugin.
        // Plugin akan: requestPermission() → onConnect → openUVCCamera() async.
        // Call resolve tidak menunggu camera benar-benar terbuka — preview akan
        // muncul beberapa ratus ms kemudian via TextureView.
        try {
          await uvcPlugin.openCamera({ deviceName: targetUvc.id })
        } catch (e: any) {
          console.warn('[ARAY] UVC openCamera rejected (permission flow async):', e)
          // v4.7.52: TETAP set uvcActiveRef=true — permission dialog mungkin muncul,
          // dan setelah user grant, onConnect akan fire dan camera terbuka async.
          // Jangan throw — kasih user kesempatan untuk retry.
        }
        uvcActiveRef.current = true
        setUvcActive(true)
        document.body.classList.add('aray-uvc-active')
        try { await uvcPlugin.showPreview({}) } catch (e) {
          console.warn('[ARAY] UVC showPreview failed (might not be implemented):', e)
        }

        // v4.7.57: Apply selected aspect ratio immediately after openCamera.
        // The textureView is created async by ensureTextureView (mainHandler.post),
        // so we retry setAspectRatio with delays to catch the moment textureView exists.
        // The useEffect [currentAspectRatio, uvcActive] also handles this, but calling
        // here ensures the ratio is applied as early as possible.
        const dims = aspectDims[currentAspectRatio] || aspectDims['9:16']
        for (let i = 1; i <= 3; i++) {
          try {
            const r: any = await uvcPlugin.setAspectRatio({ width: dims.w, height: dims.h })
            console.log(`[ARAY] UVC setAspectRatio (startCamera attempt ${i}): ${dims.w}x${dims.h}, textureViewExists=${r?.textureViewExists}`)
            if (r?.textureViewExists) break
          } catch (e) {
            console.warn(`[ARAY] UVC setAspectRatio (startCamera attempt ${i}) failed:`, e)
          }
          await new Promise(r => setTimeout(r, 500))
        }

        console.log('[ARAY] UVC camera open requested — preview should appear within ~1s')
        return true
      }

      // v4.7.45: Cek jika camera_device_id adalah external/USB — pakai Camera2Native
      const cap = (window as any).Capacitor
      const cam2 = cap?.Plugins?.Camera2Native
      if (cam2 && settings?.camera_device_id) {
        // Cek apakah device_id adalah external
        try {
          const enumResult = await cam2.enumerateCameras()
          const cams = enumResult.cameras || []
          const targetCam = cams.find((c:any) => c.id === settings.camera_device_id)
          if (targetCam?.isExternal) {
            console.log('[ARAY] Opening USB camera via Camera2Native:', targetCam.label)
            // Close getUserMedia stream dulu
            const stream = streamRef.current as MediaStream | null
            if (stream) {
              stream.getTracks().forEach((t: MediaStreamTrack) => t.stop())
              streamRef.current = null
            }
            if (videoRef.current) videoRef.current.srcObject = null
            // Open via Camera2Native
            await cam2.openCamera({ cameraId: settings.camera_device_id })
            return true
          }
        } catch (e) {
          console.warn('[ARAY] Camera2Native check failed:', e)
        }
      }
      // v4.6.5: pakai setting camera_facing ('user' atau 'environment').
      // Default 'user' (front) untuk kompatibilitas dengan versi sebelumnya.
      const facingMode = settings?.camera_facing ?? 'user'
      const constraints: MediaStreamConstraints = {
        video: {
          width: { ideal: 1280 },
          height: { ideal: 720 },
          facingMode: facingMode
        },
        audio: false
      }
      // v4.7.41: Jika user pilih device spesifik, override facingMode dengan deviceId
      if (selectedDeviceId) {
        constraints.video = { deviceId: { exact: selectedDeviceId }, width: { ideal: 1280 }, height: { ideal: 720 } }
      }
      // v4.7.41: Jika settings.camera_device_id set (dari Settings), pakai itu
      // v4.7.51: HANYA kalau bukan UVC device (UVC sudah di-handle di atas, return true).
      // Jika sampai sini dengan camera_device_id set, berarti itu bukan UVC — bisa
      // external webcam yang terlihat di getUserMedia. Pakai exact deviceId.
      if (settings?.camera_device_id) {
        constraints.video = { deviceId: { exact: settings.camera_device_id }, width: { ideal: 1280 }, height: { ideal: 720 } }
      }
      const stream = await navigator.mediaDevices.getUserMedia(constraints)
      streamRef.current = stream
      if (videoRef.current) {
        videoRef.current.srcObject = stream
        // v4.7.22: Wait for loadedmetadata sebelum play — prevent black screen
        videoRef.current.onloadedmetadata = () => {
          videoRef.current?.play().catch(() => {})
        }
        // Fallback: try play after 200ms
        setTimeout(() => { videoRef.current?.play().catch(() => {}) }, 200)
      }
      return true
    } catch (e: any) {
      console.error('[Booth] Camera error:', e)
      // v4.7.37 P1: Specific error messages
      if (e?.name === 'NotAllowedError') {
        setError('Izin kamera ditolak. Buka Settings → Apps → ARAY → Permissions → Camera → Allow.')
      } else if (e?.name === 'NotReadableError') {
        setError('Kamera sedang dipakai app lain. Tutup app lain dan retry.')
      } else if (e?.name === 'NotFoundError') {
        setError('Kamera tidak ditemukan. Pastikan kamera terhubung.')
      } else if (e?.name === 'OverconstrainedError') {
        // v4.7.51: Lebih informatif — tampilkan deviceId yang gagal
        const devId = settings?.camera_device_id || selectedDeviceId || '(none)'
        setError(
          `Constraint kamera tidak match (deviceId: ${devId}).\n\n` +
          `Kemungkinan:\n` +
          `1. USB capture card belum di-scan — buka Settings → Scan & Pilih USB Camera.\n` +
          `2. Kamera USB dicabut. Restart kamera setelah colok kembali.\n` +
          `3. deviceId tidak valid. Pilih ulang kamera di Settings.`
        )
      } else {
        setError(e?.message ?? 'Camera failed to start')
      }
      setPhase('error')
      return false
    } finally {
      // v4.7.56: Always reset the starting guard — even on error.
      cameraStartingRef.current = false
    }
  }, [settings?.camera_facing, settings?.camera_device_id, selectedDeviceId])

  // v4.6.5: switch antara front ('user') dan back ('environment') camera.
  // Restart camera stream supaya constraint facingMode baru diterapkan.
  // v4.7.40: Guard untuk prevent double switchCamera
  // v4.7.64: BLOCK when UVC active — UVC has no front/back, and close/reopen
  // causes native crash (libuvccamera can't handle fast close/open cycle →
  // USB handle not released → kernel panic → phone restart).
  const switchingRef = useRef(false)
  const switchCamera = useCallback(async () => {
    if (switchingRef.current) return  // v4.7.40: block double-tap
    // v4.7.64: Block switch when UVC active — prevents phone restart
    if (uvcActiveRef.current) {
      console.log('[ARAY] switchCamera blocked — UVC camera active (no front/back)')
      return
    }
    // v4.8.0: Block switch when PTP DSLR active — DSLR has no front/back concept
    if (ptpActiveRef.current) {
      console.log('[ARAY] switchCamera blocked — PTP DSLR active (no front/back)')
      return
    }
    switchingRef.current = true

    try {
      const current = settings?.camera_facing ?? 'user'
      const next = current === 'user' ? 'environment' : 'user'
      await updateSettings({
        camera_facing: next,
        camera_mirror: next === 'user'
      })
      setMirror(next === 'user')
      // v4.7.40: Stop palm trigger dulu — prevent freeze dari MediaPipe
      if (palmTriggerRef.current) {
        palmTriggerRef.current.dispose?.()
        palmTriggerRef.current = null
      }
      setPalmTriggerActive(false)
      setPalmState('none')
      // Stop camera + clear video element
      stopCamera()
      // v4.7.40: Tunggu 300ms (bukan 150ms) supaya stream benar-benar release
      await new Promise(resolve => setTimeout(resolve, 300))
      // Start camera dengan facingMode baru
      await startCamera()
    } finally {
      switchingRef.current = false
    }
  }, [settings?.camera_facing, updateSettings, stopCamera, startCamera])

  // Assign ke ref supaya tombol di top bar bisa panggil sebelum deklarasi literal
  switchCameraRef.current = switchCamera

  // v4.7.51: captureFrame sekarang async — bisa capture via UVC plugin (USB capture card)
  // atau via <video> drawImage (kamera built-in / webcam).
  // Return type Promise<{full, thumb} | null>.
  const captureFrame = useCallback(async (): Promise<{ full: string; thumb: string } | null> => {
    // ─── PTP path (Direct USB DSLR): capture via PTPCameraNative.capturePhoto() ───
    // v4.8.0: DSLR connected directly via USB cable (no capture card).
    // Plugin sends PTP InitiateCapture + GetObject → returns base64 JPEG at full camera resolution.
    if (ptpActiveRef.current) {
      const ptp = getPTPCameraNative()
      if (!ptp) {
        console.error('[ARAY] PTP active but plugin not available')
        return null
      }
      try {
        const result: any = await ptp.capturePhoto({})
        const base64: string | undefined = result?.base64
        if (!base64) {
          console.error('[ARAY] PTP capturePhoto returned no base64:', result)
          return null
        }
        const fullDataUrl = `data:image/jpeg;base64,${base64}`

        // Generate thumbnail by drawing full image into small canvas.
        const thumbDataUrl = await new Promise<string>((resolve) => {
          const img = new Image()
          img.onload = () => {
            try {
              const dims = aspectDims[currentAspectRatio] || aspectDims['9:16']
              const thumbW = 320
              const thumbH = Math.round(320 * dims.h / dims.w)
              const tc = document.createElement('canvas')
              tc.width = thumbW; tc.height = thumbH
              const tctx = tc.getContext('2d')
              if (!tctx) { resolve(fullDataUrl); return }
              // Cover-fit
              const ir = img.width / img.height
              const cr = thumbW / thumbH
              let sx = 0, sy = 0, sw = img.width, sh = img.height
              if (ir > cr) { sw = img.height * cr; sx = (img.width - sw) / 2 }
              else { sh = img.width / cr; sy = (img.height - sh) / 2 }
              if (mirror) { tctx.translate(thumbW, 0); tctx.scale(-1, 1) }
              if (activeFilter.canvasFilter !== 'none') tctx.filter = activeFilter.canvasFilter
              tctx.drawImage(img, sx, sy, sw, sh, 0, 0, thumbW, thumbH)
              tctx.setTransform(1, 0, 0, 1, 0, 0)
              tctx.filter = 'none'
              resolve(tc.toDataURL('image/jpeg', 0.8))
            } catch (e) {
              console.warn('[ARAY] PTP thumbnail gen failed:', e)
              resolve(fullDataUrl)
            }
          }
          img.onerror = () => resolve(fullDataUrl)
          img.src = fullDataUrl
        })
        return { full: fullDataUrl, thumb: thumbDataUrl }
      } catch (e) {
        console.error('[ARAY] PTP capturePhoto failed:', e)
        return null
      }
    }

    // ─── UVC path: capture via native plugin (TextureView bitmap) ───
    if (uvcActiveRef.current) {
      const uvc = getUVCCameraNative()
      if (!uvc) {
        console.error('[ARAY] UVC active but plugin not available')
        return null
      }
      try {
        const result: any = await uvc.capturePhoto({})
        const base64: string | undefined = result?.base64
        if (!base64) {
          console.error('[ARAY] UVC capturePhoto returned no base64:', result)
          return null
        }
        const fullDataUrl = `data:image/jpeg;base64,${base64}`

        // Generate thumbnail by drawing full image into small canvas.
        // Need to load the image first (async).
        const thumbDataUrl = await new Promise<string>((resolve) => {
          const img = new Image()
          img.onload = () => {
            try {
              const dims = aspectDims[currentAspectRatio] || aspectDims['9:16']
              const thumbW = 320
              const thumbH = Math.round(320 * dims.h / dims.w)
              const tc = document.createElement('canvas')
              tc.width = thumbW; tc.height = thumbH
              const tctx = tc.getContext('2d')
              if (!tctx) { resolve(fullDataUrl); return }
              // Cover-fit
              const ir = img.width / img.height
              const cr = thumbW / thumbH
              let sx = 0, sy = 0, sw = img.width, sh = img.height
              if (ir > cr) { sw = img.height * cr; sx = (img.width - sw) / 2 }
              else { sh = img.width / cr; sy = (img.height - sh) / 2 }
              if (mirror) { tctx.translate(thumbW, 0); tctx.scale(-1, 1) }
              if (activeFilter.canvasFilter !== 'none') tctx.filter = activeFilter.canvasFilter
              tctx.drawImage(img, sx, sy, sw, sh, 0, 0, thumbW, thumbH)
              tctx.setTransform(1, 0, 0, 1, 0, 0)
              tctx.filter = 'none'
              resolve(tc.toDataURL('image/jpeg', 0.8))
            } catch (e) {
              console.warn('[ARAY] UVC thumbnail gen failed:', e)
              resolve(fullDataUrl)
            }
          }
          img.onerror = () => resolve(fullDataUrl)
          img.src = fullDataUrl
        })
        return { full: fullDataUrl, thumb: thumbDataUrl }
      } catch (e) {
        console.error('[ARAY] UVC capturePhoto failed:', e)
        return null
      }
    }

    // ─── getUserMedia path: capture via <video> drawImage ───
    const video = videoRef.current
    const canvas = canvasRef.current
    if (!video || !canvas) return null
    if (video.videoWidth === 0 || video.videoHeight === 0) return null

    const dims = aspectDims[currentAspectRatio] || aspectDims['9:16']
    // v4.7.7: Apply photo_quality scale
    const qualityPreset = getQualityPreset(settings?.photo_quality)
    const w = Math.round(dims.w * qualityPreset.scale)
    const h = Math.round(dims.h * qualityPreset.scale)
    canvas.width = w
    canvas.height = h
    const ctx = canvas.getContext('2d')
    if (!ctx) return null

    // Apply cinematic filter to canvas
    if (activeFilter.canvasFilter !== 'none') {
      ctx.filter = activeFilter.canvasFilter
    }
    // Mirror
    if (mirror) { ctx.translate(w, 0); ctx.scale(-1, 1) }

    // Cover-fit: crop video to match canvas aspect ratio (no stretching)
    const vw = video.videoWidth
    const vh = video.videoHeight
    const canvasRatio = w / h
    const videoRatio = vw / vh
    let sx = 0, sy = 0, sw = vw, sh = vh
    if (videoRatio > canvasRatio) {
      // Video wider than canvas - crop sides
      sw = vh * canvasRatio
      sx = (vw - sw) / 2
    } else {
      // Video taller than canvas - crop top/bottom
      sh = vw / canvasRatio
      sy = (vh - sh) / 2
    }
    ctx.drawImage(video, sx, sy, sw, sh, 0, 0, w, h)
    ctx.setTransform(1, 0, 0, 1, 0, 0)
    ctx.filter = 'none'

    // v4.7.7: Use quality preset JPEG quality
    const full = canvas.toDataURL('image/jpeg', qualityPreset.jpegQuality)

    // Thumbnail - always small (320px) regardless of quality preset
    const tc = document.createElement('canvas')
    const thumbW = 320
    const thumbH = Math.round(320 * dims.h / dims.w)
    tc.width = thumbW; tc.height = thumbH
    const tctx = tc.getContext('2d')
    if (!tctx) return { full, thumb: full }
    if (activeFilter.canvasFilter !== 'none') tctx.filter = activeFilter.canvasFilter
    if (mirror) { tctx.translate(thumbW, 0); tctx.scale(-1, 1) }
    tctx.drawImage(video, sx, sy, sw, sh, 0, 0, thumbW, thumbH)
    tctx.setTransform(1, 0, 0, 1, 0, 0)
    const thumb = tc.toDataURL('image/jpeg', 0.8)
    return { full, thumb }
  }, [mirror, activeFilter, currentAspectRatio, settings?.photo_quality])

  const performCapture = useCallback(async (retakeShotNumber?: number) => {
    if (!activeEvent) {
      setError('No active event selected. Create one in Events first.')
      setPhase('error')
      return
    }

    // v4.7.51: captureFrame sekarang async (UVC capture lewat native plugin).
    const frames = await captureFrame()
    if (!frames) {
      setError('Failed to capture frame. Camera may not be ready.')
      setPhase('error')
      return
    }

    // v4.7.13: Flash effect sudah di-set di runCountdown (sebelum phase=flash)
    // supaya sync dengan "YAP!" text. Tidak perlu set lagi di sini.

    try {
      let sessionId = (window as any).__aray_current_session_id as string | undefined
      if (!sessionId) {
        const sessionResult = await window.aray.sessions.create(activeEvent.id, 'photo', totalShots)
        if (!sessionResult.success) throw new Error('Failed to create session')
        sessionId = (sessionResult.data as any).id
        ;(window as any).__aray_current_session_id = sessionId
      }

      const shotNum = retakeShotNumber ?? currentShot
      setCapturedShots((prev) => {
        // v4.6.2: Retake individual shot — replace existing shot data
        const idx = prev.findIndex(s => s.shotNumber === shotNum)
        if (idx !== -1) {
          const updated = [...prev]
          updated[idx] = { shotNumber: shotNum, mediaId: `temp_${shotNum}`, dataUrl: frames.full }
          return updated
        }
        return [...prev, { shotNumber: shotNum, mediaId: `temp_${shotNum}`, dataUrl: frames.full }]
      })
      console.log('[Booth] Shot', shotNum, retakeShotNumber ? 'RETAKE' : '', 'captured (in-memory only)')
    } catch (e: any) {
      setError(e.message)
      setPhase('error')
    }
  }, [activeEvent, captureFrame, currentShot, totalShots])

  // ─── VIDEO RECORDING (canvas-based for filter support) ────────
  const canvasRecordRef = useRef<HTMLCanvasElement | null>(null)
  const rafRecordRef = useRef<number | null>(null)
  const recordTimeoutRef = useRef<ReturnType<typeof setTimeout> | null>(null)

  // v4.5.0: cleanupAllRecording — bersihkan SEMUA refs/timers dari recording sebelumnya.
  // Dipanggil sebelum startRecording dan saat Retake/Done untuk prevent:
  // - Double countdown (timer lama masih running)
  // - Flicker (recordingTimer interval masih jalan)
  // - Draw loop conflict (rafRecordRef lama masih jalan)
  // - Video tidak tersimpan (MediaRecorder state conflict)
  const cleanupAllRecording = useCallback(() => {
    console.log('[Booth] cleanupAllRecording — clearing all refs/timers')
    // Stop MediaRecorder
    if (mediaRecorderRef.current) {
      try {
        if (mediaRecorderRef.current.state !== 'inactive') {
          mediaRecorderRef.current.stop()
        }
      } catch (e) {
        console.warn('[Booth] Error stopping MediaRecorder:', e)
      }
      mediaRecorderRef.current = null
    }
    // Cancel draw loop
    if (rafRecordRef.current) {
      cancelAnimationFrame(rafRecordRef.current)
      rafRecordRef.current = null
    }
    // Clear recording timer (interval yang update recordingTime)
    if (recordingTimerRef.current) {
      clearInterval(recordingTimerRef.current)
      recordingTimerRef.current = null
    }
    // Clear auto-stop timeout
    if (recordTimeoutRef.current) {
      clearTimeout(recordTimeoutRef.current)
      recordTimeoutRef.current = null
    }
    // Reset state
    setIsRecording(false)
    setRecordingTime(0)
    setVideoDuration(0)
    setCountdown(0)
    // Clear recorded chunks
    recordedChunksRef.current = []
  }, [])

  const stopRecording = useCallback(() => {
    cleanupAllRecording()
  }, [cleanupAllRecording])

  const startRecording = useCallback(() => {
    const video = videoRef.current

    // v4.5.0: Cleanup any leftover recording state from previous session.
    // Ini prevent: double countdown, flicker, draw loop conflict, video tidak tersimpan.
    cleanupAllRecording()

    // Get selected video template
    const template = VIDEO_TEMPLATES.find(t => t.id === selectedVideoTemplate) || VIDEO_TEMPLATES[0]
    const duration = template.duration
    const filter = activeFilterRef.current
    const mir = mirrorRef.current

    // Combine camera filter + template filter
    const camFilter = filter.canvasFilter !== 'none' ? filter.canvasFilter : ''
    const templateFilter = template.filterCss || ''
    const combinedFilter = (camFilter + ' ' + templateFilter).trim()

    console.log('[Booth] startRecording — template:', template.id, 'duration:', duration, 'motion:', template.motionType, 'filter:', filter.id, 'uvc:', uvcActiveRef.current, 'ptp:', ptpActiveRef.current)

    // v4.8.0: PTP / Direct USB DSLR — DSLRs do not support real-time video capture via PTP.
    // Block video recording and inform the user. Photo booth mode is the correct path.
    if (ptpActiveRef.current) {
      setError(
        'Mode video tidak didukung dengan Direct USB DSLR.\n\n' +
        'DSLR via PTP hanya bisa capture foto (bukan video real-time).\n\n' +
        'Solusi:\n' +
        '1. Untuk video: ganti Camera source ke Built-in atau USB Capture Card di Settings.\n' +
        '2. Atau pakai mode Photo Only di Settings → Shared Settings → Booth mode.'
      )
      setPhase('error')
      return
    }

    try {
      const canvas = document.createElement('canvas')
      const dims = aspectDims[currentAspectRatio] || aspectDims['9:16']
      const w = dims.w
      const h = dims.h
      canvas.width = w
      canvas.height = h
      canvasRecordRef.current = canvas
      const ctx = canvas.getContext('2d')
      if (!ctx) throw new Error('Canvas context failed')

      const startTime = Date.now()
      const uvcPlugin = getUVCCameraNative()

      // ─── UVC recording path (v4.7.55) ───
      // UVC camera has no <video> stream (preview is native TextureView).
      // Capture frames via UVCCameraNative.capturePhoto() → base64 JPEG → Image → canvas drawImage.
      // Frame rate limited by capturePhoto speed (~10-15fps), but produces a real video.
      if (uvcActiveRef.current && uvcPlugin) {
        let lastImage: HTMLImageElement | null = null
        let lastImageReady = false

        const drawUvcFrame = () => {
          const elapsed = (Date.now() - startTime) / 1000
          if (lastImageReady && lastImage) {
            drawMotionFrame(ctx, lastImage, w, h, template.motionType, elapsed, duration, mir, combinedFilter)
          }
          rafRecordRef.current = requestAnimationFrame(drawUvcFrame)
        }
        drawUvcFrame()

        // v4.7.56: Capture loop with proper backpressure + memory cleanup.
        // Previous version: no backpressure → Image accumulation → OOM.
        // Now: only one capturePhoto in-flight at a time, previous Image explicitly
        // dereferenced, lower frame rate (10fps = 100ms interval) to reduce pressure.
        let capturing = true
        const captureLoop = async () => {
          while (capturing) {
            try {
              const result: any = await uvcPlugin.capturePhoto({})
              if (!capturing) break  // check after await — recording may have stopped
              const base64 = result?.base64
              if (base64) {
                // v4.7.56: Release previous Image's data URL reference to help GC.
                // Setting lastImage = null + lastImageReady = false prevents drawUvcFrame
                // from using a stale Image while the new one loads.
                const oldImage = lastImage
                lastImage = null
                lastImageReady = false
                if (oldImage) {
                  oldImage.src = ''  // release data URL string reference
                }

                const img = new Image()
                img.onload = () => {
                  if (capturing) {
                    lastImage = img
                    lastImageReady = true
                  } else {
                    img.src = ''  // release if recording stopped before load
                  }
                }
                img.onerror = () => {
                  img.src = ''  // release on error
                }
                img.src = `data:image/jpeg;base64,${base64}`
              }
            } catch (e) {
              console.warn('[Booth] UVC frame capture failed:', e)
            }
            // v4.7.56: 100ms interval = 10fps target. Lower than before (15fps) to
            // reduce native Bitmap allocation pressure (each capturePhoto = 3.7MB native).
            await new Promise(r => setTimeout(r, 100))
          }
        }
        captureLoop()

        // Store capturing flag for cleanup
        ;(canvas as any)._uvcCapturing = () => { capturing = false }

        // Capture stream from canvas — 30fps
        const canvasStream = canvas.captureStream(30)

        let mimeType = 'video/webm;codecs=vp9'
        if (!MediaRecorder.isTypeSupported(mimeType)) {
          mimeType = 'video/webm;codecs=vp8'
          if (!MediaRecorder.isTypeSupported(mimeType)) mimeType = 'video/webm'
        }

        const recorder = new MediaRecorder(canvasStream, { mimeType, videoBitsPerSecond: 5000000 })
        recordedChunksRef.current = []

        recorder.ondataavailable = (e) => {
          if (e.data.size > 0) recordedChunksRef.current.push(e.data)
        }
        recorder.onerror = (e: any) => {
          console.error('[Booth] MediaRecorder error (UVC):', e)
          setError('Video recorder error. Silakan retry.')
          setPhase('error')
        }
        recorder.onstop = async () => {
          capturing = false
          if (rafRecordRef.current) {
            cancelAnimationFrame(rafRecordRef.current)
            rafRecordRef.current = null
          }
          const rawBlob = new Blob(recordedChunksRef.current, { type: 'video/webm' })
          console.log('[Booth] UVC video recorded:', rawBlob.size, 'bytes, template:', template.id)
          if (rawBlob.size === 0) {
            console.error('[Booth] Video blob is EMPTY')
            setError('Video recording failed — no data captured')
            setPhase('error')
            return
          }
          console.log('[Booth] Converting to base64...')
          try {
            const arrayBuffer = await rawBlob.arrayBuffer()
            const bytes = new Uint8Array(arrayBuffer)
            let binary = ''
            const chunkSize = 0x8000
            for (let i = 0; i < bytes.length; i += chunkSize) {
              binary += String.fromCharCode.apply(null, Array.from(bytes.subarray(i, i + chunkSize)) as any)
            }
            const base64 = btoa(binary)
            console.log('[Booth] Base64 length:', base64.length)
            if (activeEvent) {
              let sessionId = (window as any).__aray_current_session_id
              if (!sessionId) {
                console.log('[Booth] Creating new video session...')
                const sr = await window.aray.sessions.create(activeEvent.id, 'video', 1)
                if (sr.success) {
                  sessionId = (sr.data as any).id
                  ;(window as any).__aray_current_session_id = sessionId
                  console.log('[Booth] Video session created:', sessionId)
                } else {
                  console.error('[Booth] Failed to create video session:', sr)
                  setError('Failed to create video session: ' + ((sr as any).error?.message || 'unknown'))
                  setPhase('error')
                  return
                }
              }
              console.log('[Booth] Saving UVC video, session:', sessionId, 'template:', template.id)
              const saveResult = await window.aray.media.saveVideo({
                event_id: activeEvent.id,
                session_id: sessionId,
                video_base64: base64,
                mime_type: 'video/webm',
                video_style: template.id,
                filter: filter.id
              })
              console.log('[Booth] Save result:', saveResult.success)
              if (saveResult.success) {
                const videoMedia = saveResult.data as ArayMedia
                addMedia(videoMedia)
                setCompositeMediaId(videoMedia.id)
                console.log('[Booth] UVC video saved successfully!')
              } else {
                console.error('[Booth] Save failed:', (saveResult as any).error)
                setError('Failed to save video: ' + ((saveResult as any).error?.message || 'unknown'))
                setPhase('error')
              }
            }
          } catch (e: any) {
            console.error('[Booth] Video save error:', e)
            setError('Video save failed: ' + e.message)
            setPhase('error')
          }
        }

        recorder.start(100)
        mediaRecorderRef.current = recorder
        setIsRecording(true)
        setRecordingTime(0)
        setVideoDuration(duration)

        const recStartTime = Date.now()
        console.log('[Booth] UVC recording started, target:', duration, 's')

        recordingTimerRef.current = setInterval(() => {
          const elapsed = Math.floor((Date.now() - recStartTime) / 1000)
          setRecordingTime(elapsed)
        }, 500)

        recordTimeoutRef.current = setTimeout(() => {
          const actual = Math.floor((Date.now() - recStartTime) / 1000)
          console.log('[Booth] Auto-stop at', actual, 's')
          if (rafRecordRef.current) { cancelAnimationFrame(rafRecordRef.current); rafRecordRef.current = null }
          if (recordingTimerRef.current) { clearInterval(recordingTimerRef.current); recordingTimerRef.current = null }
          if (mediaRecorderRef.current && mediaRecorderRef.current.state !== 'inactive') {
            mediaRecorderRef.current.stop()
          }
          setIsRecording(false)
          setPhase('result')
        }, duration * 1000)

        return  // UVC path complete — don't fall through to getUserMedia path
      }

      // ─── getUserMedia recording path (original) ───
      if (!video || !streamRef.current) return

      // Draw loop with motion effect — ALL effects applied HERE, in real-time
      const drawFrame = () => {
        // v4.7.37 P1: Cek stream masih active — stop recording jika camera mati
        if (!streamRef.current || !streamRef.current.active) {
          console.warn('[Booth] Camera stream died during recording — stopping')
          if (mediaRecorderRef.current && mediaRecorderRef.current.state !== 'inactive') {
            mediaRecorderRef.current.stop()
          }
          setError('Kamera terputus saat merekam. Silakan retry.')
          setPhase('error')
          return
        }
        if (video.videoWidth > 0) {
          const elapsed = (Date.now() - startTime) / 1000
          drawMotionFrame(ctx, video, w, h, template.motionType, elapsed, duration, mir, combinedFilter)
        }
        rafRecordRef.current = requestAnimationFrame(drawFrame)
      }
      drawFrame()

      // Capture stream from canvas — 30fps, reliable
      const canvasStream = canvas.captureStream(30)

      let mimeType = 'video/webm;codecs=vp9'
      if (!MediaRecorder.isTypeSupported(mimeType)) {
        mimeType = 'video/webm;codecs=vp8'
        if (!MediaRecorder.isTypeSupported(mimeType)) mimeType = 'video/webm'
      }

      const recorder = new MediaRecorder(canvasStream, { mimeType, videoBitsPerSecond: 5000000 })
      recordedChunksRef.current = []

      recorder.ondataavailable = (e) => {
        if (e.data.size > 0) recordedChunksRef.current.push(e.data)
      }
      // v4.7.37 P1: Handle recorder errors
      recorder.onerror = (e: any) => {
        console.error('[Booth] MediaRecorder error:', e)
        setError('Video recorder error. Silakan retry.')
        setPhase('error')
      }

      recorder.onstop = async () => {
        if (rafRecordRef.current) {
          cancelAnimationFrame(rafRecordRef.current)
          rafRecordRef.current = null
        }

        const rawBlob = new Blob(recordedChunksRef.current, { type: 'video/webm' })
        console.log('[Booth] Video recorded:', rawBlob.size, 'bytes, template:', template.id)

        if (rawBlob.size === 0) {
          console.error('[Booth] Video blob is EMPTY')
          setError('Video recording failed — no data captured')
          setPhase('error')
          return
        }

        // Convert to base64 and save — NO post-processing needed
        console.log('[Booth] Converting to base64...')
        try {
          const arrayBuffer = await rawBlob.arrayBuffer()
          const bytes = new Uint8Array(arrayBuffer)
          let binary = ''
          const chunkSize = 0x8000
          for (let i = 0; i < bytes.length; i += chunkSize) {
            binary += String.fromCharCode.apply(null, Array.from(bytes.subarray(i, i + chunkSize)) as any)
          }
          const base64 = btoa(binary)
          console.log('[Booth] Base64 length:', base64.length)

          if (activeEvent) {
            let sessionId = (window as any).__aray_current_session_id
            if (!sessionId) {
              console.log('[Booth] Creating new video session...')
              const sr = await window.aray.sessions.create(activeEvent.id, 'video', 1)
              if (sr.success) {
                sessionId = (sr.data as any).id
                ;(window as any).__aray_current_session_id = sessionId
                console.log('[Booth] Video session created:', sessionId)
              } else {
                console.error('[Booth] Failed to create video session:', sr)
                setError('Failed to create video session: ' + ((sr as any).error?.message || 'unknown'))
                setPhase('error')
                return
              }
            }
            console.log('[Booth] Saving video, session:', sessionId, 'template:', template.id)
            const saveResult = await window.aray.media.saveVideo({
              event_id: activeEvent.id,
              session_id: sessionId,
              video_base64: base64,
              mime_type: 'video/webm',
              video_style: template.id,
              filter: filter.id
            })
            console.log('[Booth] Save result:', saveResult.success)
            if (saveResult.success) {
              const videoMedia = saveResult.data as ArayMedia
              addMedia(videoMedia)
              // v4.7.31: Set compositeMediaId untuk video juga — supaya queueNumber tampil
              setCompositeMediaId(videoMedia.id)
              console.log('[Booth] Video saved successfully!')
            } else {
              console.error('[Booth] Save failed:', (saveResult as any).error)
              setError('Failed to save video: ' + ((saveResult as any).error?.message || 'unknown'))
              setPhase('error')
            }
          }
        } catch (e: any) {
          console.error('[Booth] Video save error:', e)
          setError('Video save failed: ' + e.message)
          setPhase('error')
        }
      }

      // Start recording with 100ms timeslice
      recorder.start(100)
      mediaRecorderRef.current = recorder
      setIsRecording(true)
      setRecordingTime(0)
      setVideoDuration(duration)

      const recStartTime = Date.now()
      console.log('[Booth] Recording started, target:', duration, 's')

      // Display timer
      recordingTimerRef.current = setInterval(() => {
        const elapsed = Math.floor((Date.now() - recStartTime) / 1000)
        setRecordingTime(elapsed)
      }, 500)

      // Exact auto-stop
      recordTimeoutRef.current = setTimeout(() => {
        const actual = Math.floor((Date.now() - recStartTime) / 1000)
        console.log('[Booth] Auto-stop at', actual, 's')

        if (rafRecordRef.current) { cancelAnimationFrame(rafRecordRef.current); rafRecordRef.current = null }
        if (recordingTimerRef.current) { clearInterval(recordingTimerRef.current); recordingTimerRef.current = null }
        if (mediaRecorderRef.current && mediaRecorderRef.current.state !== 'inactive') {
          mediaRecorderRef.current.stop()
        }
        setIsRecording(false)
        setPhase('result')
      }, duration * 1000)

    } catch (e: any) {
      console.error('[Booth] Recording start failed:', e)
      setError(e.message)
      setPhase('error')
    }
  }, [activeEvent, addMedia, selectedVideoTemplate, currentAspectRatio, cleanupAllRecording])

  // ─── AUTO-COMPOSITE (template) ─────────────────────────────────
  const compositingRef = useRef(false)  // v4.7.27: prevent double-composite
  const runComposite = useCallback(async () => {
    if (compositingRef.current) {
      console.log('[Booth] runComposite BLOCKED — already compositing')
      return
    }
    compositingRef.current = true
    const templateId = settings?.selected_template_id || 'classic-strip-4'

    // Check built-in templates first
    const builtinTemplate = TEMPLATES.find(t => t.id === templateId)
    // Check custom templates
    const customTemplates = getCustomTemplates()
    const customTemplate = customTemplates.find(t => t.id === templateId)

    if (!builtinTemplate && !customTemplate) {
      console.warn('[Booth] No template found for id:', templateId)
      return
    }

    const requiredShots = builtinTemplate?.shotCount || customTemplate?.shotCount || 4
    if (capturedShots.length < requiredShots) {
      console.warn('[Booth] Not enough shots:', capturedShots.length, 'needed:', requiredShots)
      return
    }

    setCompositing(true)
    try {
      const photoUrls = capturedShots.map(s => s.dataUrl)
      let composite: string | null = null

      if (customTemplate) {
        // Custom template: use compositeCustomTemplate
        console.log('[Booth] Compositing with custom template:', customTemplate.name)
        composite = await compositeCustomTemplate(customTemplate, photoUrls, currentAspectRatio, settings?.photo_fit_mode)
      } else if (builtinTemplate) {
        // Built-in template: use compositeTemplate
        console.log('[Booth] Compositing with built-in template:', builtinTemplate.name)
        composite = await compositeTemplate(builtinTemplate, photoUrls, currentAspectRatio, settings?.photo_fit_mode)
      }

      if (composite && activeEvent) {
        const sessionId = (window as any).__aray_current_session_id
        const base64 = composite.split(',')[1]
        const saveResult = await window.aray.media.saveComposite({
          event_id: activeEvent.id,
          session_id: sessionId,
          image_base64: base64,
          mime_type: 'image/jpeg'
        })
        if (saveResult.success) {
          const compositeMedia = saveResult.data as ArayMedia
          setCompositeUrl(composite)
          setCompositeMediaId(compositeMedia.id)
          addMedia(compositeMedia)
          console.log('[Booth] Composite saved successfully — media id:', compositeMedia.id,
            '(this is the ONLY file saved for this session — raw shots were kept in-memory only)')
        } else {
          // v4.6.8 P0#3: Surface save failure ke user — sebelumnya silent fail
          // yang bisa bikin operator pikir sukses padahal file tidak tersimpan
          // (disk penuh, path invalid, I/O error). Untuk acara 5000 peserta, ini
          // show-stopper karena data loss silent.
          console.error('[Booth] saveComposite FAILED:', saveResult.error)
          setError(`Gagal menyimpan foto: ${saveResult.error?.message || saveResult.error || 'Unknown error'}. Cek storage tersedia.`)
          setPhase('error')
        }
      }
    } catch (e: any) {
      console.error('[Booth] Composite failed:', e)
      // v4.6.8 P0#3: Surface composite exception ke user juga
      setError(`Composite gagal: ${e?.message || e}. Silakan retry.`)
      setPhase('error')
    } finally {
      setCompositing(false)
      compositingRef.current = false
    }
  }, [capturedShots, settings?.selected_template_id, activeEvent, addMedia])

  // Auto-composite when entering result phase (photo mode only)
  // v4.7.27: Check compositing + compositingRef to prevent double-execution
  useEffect(() => {
    if (phase === 'result' && mode === 'photo' && capturedShots.length > 0 && !compositeUrl && !compositing && !compositingRef.current) {
      runComposite()
    }
  }, [phase, mode, capturedShots, compositeUrl, compositing, runComposite])

  // v4.7.30: Fetch queue number saat composite berhasil disimpan
  useEffect(() => {
    if (compositeMediaId && activeEvent) {
      window.aray.media.stats(activeEvent.id).then((result: any) => {
        if (result?.success) {
          const total = (result.data as any).total || 0
          setQueueNumber(String(total).padStart(3, '0'))
        }
      })
    } else {
      setQueueNumber('...')
    }
  }, [compositeMediaId, activeEvent])

  // v4.6.2: Retake individual shot — user klik foto hasil di result screen,
  // hanya foto itu yang di-retake, bukan dari awal.
  const [retakeShotNumber, setRetakeShotNumber] = useState<number | null>(null)

  const retakeShot = useCallback((shotNumber: number) => {
    console.log('[Booth] Retake shot', shotNumber)
    setRetakeShotNumber(shotNumber)
    setCurrentShot(shotNumber)
    setCompositeUrl(null)
    setCompositeMediaId(null)
    setPhase('preview')
  }, [])

  // v4.6.2: runCountdown support retake individual shot
  const runCountdown = useCallback(async () => {
    if (mode === 'video') {
      for (let i = countdownSeconds; i > 0; i--) {
        setCountdown(i)
        setPhase('countdown')
        await sleep(1000)
      }
      setCountdown(0)
      // v4.7.32: Kembali ke setPhase('preview') — TIDAK pakai flash untuk video.
      // Palm trigger glitch di-fix dengan isRecording check di palm trigger effect.
      setPhase('preview')
      await sleep(100)
      startRecording()  // startRecording akan set isRecording=true
      return
    }

    const shotToCapture = retakeShotNumber ?? currentShot
    // v4.7.22: Set phase='countdown' di sini juga (bukan hanya di caller)
    // supaya countdown pasti muncul bahkan kalau caller lupa set phase
    // v4.7.79: Skip countdown loop if hardware_shutter_no_countdown enabled
    // (instant capture from hardware shutter — no 3-2-1 countdown)
    if (!(settings?.hardware_shutter_no_countdown && mode === 'photo')) {
      setPhase('countdown')
      for (let i = countdownSeconds; i > 0; i--) {
        setCountdown(i)
        await sleep(1000)
      }
    }
    // v4.7.26: Capture frame DULU, LALU flash + YAP! bersamaan.
    // v4.7.51: captureFrame sekarang async (UVC capture lewat native plugin).
    
    // 1. Capture frame (await — UVC path butuh native round-trip)
    const frames = await captureFrame()
    if (!frames) {
      setError('Failed to capture frame. Camera may not be ready.')
      setPhase('error')
      return
    }
    
    // 2. Flash + YAP! muncul BERSAMAAN dengan moment capture
    setPhase('flash')
    setLastFlash(true)
    
    // 3. Simpan frame ke MEMORY saja (tidak save ke disk).
    // Composite (dengan template) akan di-save ke disk di result phase.
    // v4.7.26: JANGAN saveCapturedFrame — itu bikin 2 foto (raw + composite).
    // Hanya composite yang disimpan ke disk.
    try {
      let sessionId = (window as any).__aray_current_session_id as string | undefined
      if (!sessionId) {
        const sessionResult = await window.aray.sessions.create(activeEvent.id, 'photo', totalShots)
        if (!sessionResult.success) throw new Error('Failed to create session')
        sessionId = (sessionResult.data as any).id
        ;(window as any).__aray_current_session_id = sessionId
      }

      const shotNum = retakeShotNumber ?? currentShot
      setCapturedShots((prev) => {
        const existing = prev.find((s) => s.shotNumber === shotNum)
        if (existing) {
          return prev.map((s) => s.shotNumber === shotNum ? { ...s, dataUrl: frames.full, mediaId: '' } : s)
        }
        return [...prev, { shotNumber: shotNum, mediaId: '', dataUrl: frames.full }]
      })
    } catch (e: any) {
      console.error('[Booth] Capture failed:', e)
    }
    
    // 4. Flash off + tunggu sebentar sebelum next phase
    setLastFlash(false)
    // v4.7.68: Reduced from 300ms to 150ms — was causing noticeable lag between shots.
    // 150ms is enough for flash effect to register visually.
    await sleep(150)

    // v4.6.2: If retaking, go back to result. Otherwise continue sequence.
    if (retakeShotNumber) {
      setRetakeShotNumber(null)
      setPhase('result')
    } else if (currentShot < totalShots) {
      setCurrentShot((n) => n + 1)
      // v4.7.38: Reset hidePalmTrigger untuk foto kedua — palm trigger UI harus muncul lagi
      setHidePalmTrigger(false)
      // v4.7.68: Set phase to 'preview' immediately — palm trigger will re-activate
      // in the background. Don't wait for palm trigger to be ready before showing preview.
      setPhase('preview')
    } else {
      setPhase('result')
    }
  }, [countdownSeconds, performCapture, currentShot, totalShots, mode, startRecording, retakeShotNumber, settings?.hardware_shutter_no_countdown])

  // Keep runCountdownRef in sync so the palm trigger callback always calls the
  // latest runCountdown (otherwise shot 2+ would re-run shot 1's closure).
  useEffect(() => { runCountdownRef.current = runCountdown }, [runCountdown])
  // v4.3.7: Keep startRecordingRef in sync untuk palm trigger video mode
  useEffect(() => { startRecordingRef.current = startRecording }, [startRecording])

  // v4.7.110: Keep camera alive across tab switches — don't stopCamera on unmount
  useEffect(() => {
    return () => {
      ;(window as any).__aray_current_session_id = undefined
    }
  }, [])

  // v4.7.68: Pre-create session when entering preview phase — eliminates lag
  // on first capture. Session creation is async IPC; doing it during countdown
  // causes 200-500ms delay. Pre-creating when entering preview hides this latency.
  useEffect(() => {
    if (phase === 'preview' && activeEvent && !(window as any).__aray_current_session_id) {
      window.aray.sessions.create(activeEvent.id, 'photo', totalShots).then((result: any) => {
        if (result.success && !(window as any).__aray_current_session_id) {
          ;(window as any).__aray_current_session_id = (result.data as any).id
          console.log('[Booth] Session pre-created:', (result.data as any).id)
        }
      }).catch(() => {})
    }
  }, [phase, activeEvent, totalShots])

  // v4.6.4: Auto-set mode from settings. If 'photo' or 'video', lock mode.
  // If 'combined', user can switch in greeting screen.
  useEffect(() => {
    if (boothModeSetting === 'photo') setMode('photo')
    else if (boothModeSetting === 'video') setMode('video')
    // combined: don't override, let user choose
  }, [boothModeSetting])

  // v4.6.4: Determine if mode selector should be shown in greeting
  const showModeSelector = boothModeSetting === 'combined'

  // v4.7.37 P0: Comprehensive cleanup on unmount — camera + recording + palm trigger
  // v4.7.90: DON'T stop camera on unmount — keep UVC alive across tab switches.
  // Only stop recording + palm trigger. Camera will be cleaned up when app exits.
  useEffect(() => {
    return () => {
      // Stop recording (prevent leak: MediaRecorder + timer + raf + canvas)
      if (mediaRecorderRef.current && mediaRecorderRef.current.state !== 'inactive') {
        mediaRecorderRef.current.stop()
      }
      mediaRecorderRef.current = null
      if (recordingTimerRef.current) clearInterval(recordingTimerRef.current)
      if (recordTimeoutRef.current) clearTimeout(recordTimeoutRef.current)
      if (rafRecordRef.current) cancelAnimationFrame(rafRecordRef.current)
      canvasRecordRef.current = null
      // Stop palm trigger
      if (palmTriggerRef.current) {
        palmTriggerRef.current.dispose?.()
        palmTriggerRef.current = null
      }
      // v4.7.90: DON'T stop camera here — keep it alive for tab switches.
      // Camera will be cleaned up when app truly exits (handleOnDestroy in native).
      //;(window as any).__aray_current_session_id = undefined
    }
  }, [])

  // Auto-start camera on greeting screen for live background
  // v4.7.90: Camera stays alive across tab switches (cleanup doesn't stop it).
  // Only start if neither getUserMedia stream nor UVC is active.
  useEffect(() => {
    if (uvcActiveRef.current && !uvcActive) {
      setUvcActive(true)
      document.body.classList.add('aray-uvc-active')
      if (uvcPreviewReadyRef.current) setUvcPreviewReady(true)
      const uvc = getUVCCameraNative()
      if (uvc) { try { uvc.showPreview({}).catch(() => {}) } catch (e) {} }
      return
    }
    if (phase === 'greeting' && !streamRef.current && !uvcActiveRef.current && !ptpActiveRef.current) {
      console.log('[Booth] Greeting: starting camera (streamRef null, uvcActive false, ptpActive false)')
      startCamera()
      enumerateCameras()  // v4.7.41: list cameras saat greeting
      // v4.6.8: Trigger event session lock — grace period 72 jam aktif
      ;(window as any).aray?.license?.startEventSession?.()
      // v4.7.13: Preload PalmTrigger MediaPipe scripts saat greeting (bukan saat preview)
      // Supaya saat user masuk preview, palm trigger langsung siap tanpa delay loading
      if (settings?.palm_trigger && !palmTriggerRef.current) {
        import('../services/palm-trigger').then(({ PalmTrigger }) => {
          if (!palmTriggerRef.current && phase === 'greeting') {
            palmTriggerRef.current = new PalmTrigger()
            // Preload scripts + model (tidak start detection, cuma load assets)
            palmTriggerRef.current.preload?.()
            console.log('[Booth] PalmTrigger preloaded during greeting')
          }
        }).catch(() => {})
      }
    }
  }, [phase, startCamera, settings?.palm_trigger])

  // ─────────────────────────────────────────────────────────────
  // v5.0.0 (AlphaBooth parity): PTP physical shutter trigger.
  // PTPCameraNativePlugin's event drain loop detects ObjectAdded events from the
  // DSLR's physical shutter button (when not capturing) and emits
  // 'physicalShutter' via Capacitor notifyListeners. Press the shutter on the
  // Sony A7 body → ARAY starts the capture sequence (like AlphaBooth).
  // ─────────────────────────────────────────────────────────────
  const ptpPhaseRef = useRef(phase)
  ptpPhaseRef.current = phase
  const ptpRecordingRef = useRef(isRecording)
  ptpRecordingRef.current = isRecording
  const ptpRunCountdownRef = useRef(runCountdown)
  ptpRunCountdownRef.current = runCountdown
  const ptpShutterCooldownRef = useRef(0)

  useEffect(() => {
    const cap = (window as any).Capacitor
    const plugin = cap?.Plugins?.PTPCameraNative
    if (!plugin || typeof plugin.addListener !== 'function') return
    let sub: any = null
    let cancelled = false
    try {
      plugin.addListener('physicalShutter', () => {
        if (cancelled) return
        if (!ptpActiveRef.current) return
        if (ptpPhaseRef.current !== 'preview' && ptpPhaseRef.current !== 'greeting') return
        if (ptpRecordingRef.current) return
        const now = Date.now()
        if (now - ptpShutterCooldownRef.current < 3000) return
        ptpShutterCooldownRef.current = now
        console.log('[Booth] PTP physical shutter → trigger capture sequence')
        try { ptpRunCountdownRef.current?.() } catch (e) {
          console.warn('[Booth] PTP physical shutter trigger failed:', e)
        }
      }).then((s: any) => { sub = s }).catch(() => {})
    } catch { /* listener API unavailable */ }
    return () => {
      cancelled = true
      try { sub?.remove?.() } catch {}
    }
  }, [])

  // v4.6.8 P2#9: Auto-recover camera saat app resume dari background.
  // Android WebView pause camera saat app background. Saat resume, stream mati
  // tapi streamRef masih reference stream lama → video.play() fail.
  // Fix: dengar visibilitychange, kalau visible lagi dan stream mati → restart.
  useEffect(() => {
    const handleVisibility = () => {
      if (document.visibilityState === 'visible') {
        // Cek apakah stream masih aktif
        if (streamRef.current) {
          const tracks = streamRef.current.getTracks()
          const live = tracks.length > 0 && tracks.every(t => t.readyState === 'live')
          if (!live) {
            // v4.7.37 P1: Jika sedang recording, stop recording dulu
            if (isRecording) {
              console.warn('[Booth] Camera died during recording — stopping recording')
              if (mediaRecorderRef.current && mediaRecorderRef.current.state !== 'inactive') {
                mediaRecorderRef.current.stop()
              }
              setIsRecording(false)
              setError('Kamera terputus saat merekam. Silakan retry.')
              setPhase('error')
              return
            }
            // v4.7.64: UVC cameras don't have getUserMedia stream — streamRef is
            // always null for UVC. Don't restart UVC on visibilitychange (close/
            // reopen causes native crash). UVC handles its own lifecycle.
            if (uvcActiveRef.current) {
              console.log('[Booth] UVC active on resume — no restart needed (UVC manages own lifecycle)')
              return
            }
            // v4.8.0: PTP DSLR manages its own USB session; don't restart on resume.
            if (ptpActiveRef.current) {
              console.log('[Booth] PTP DSLR active on resume — no restart needed')
              return
            }
            console.log('[Booth] Camera stream dead after resume — restarting')
            stopCamera()
            setTimeout(() => { startCamera() }, 200)
          }
        } else if (phase === 'greeting' || phase === 'preview') {
          // v4.7.64: Don't restart UVC on resume — it's still active
          if (uvcActiveRef.current) {
            console.log('[Booth] UVC still active on resume — no restart')
            return
          }
          // v4.8.0: Don't restart PTP on resume — DSLR session is still active
          if (ptpActiveRef.current) {
            console.log('[Booth] PTP still active on resume — no restart')
            return
          }
          console.log('[Booth] No stream after resume — starting camera')
          startCamera()
        }
      }
    }
    document.addEventListener('visibilitychange', handleVisibility)
    return () => document.removeEventListener('visibilitychange', handleVisibility)
  }, [phase, startCamera, stopCamera])

  // v4.7.51: Toggle native TextureView visibility berdasarkan phase.
  // TextureView (UVC preview) ada di belakang WebView. Saat phase menampilkan
  // konten WebView penuh (review/result/error), hide TextureView supaya tidak
  // konflik. Saat preview/countdown/flash, show TextureView supaya live camera
  // tetap visible di belakang overlay WebView (countdown number, flash).
  // v4.7.52: Also toggle body class + uvcActive state so CSS transparency applies.
  useEffect(() => {
    const uvc = getUVCCameraNative()
    if (!uvc || !uvcActiveRef.current) return
    const showPhases: BoothPhase[] = ['preview', 'countdown', 'flash', 'greeting']
    const shouldShow = showPhases.includes(phase)
    if (shouldShow) {
      try { uvc.showPreview({}).catch(() => {}) } catch (e) {}
      document.body.classList.add('aray-uvc-active')
      // v4.7.90: Don't setUvcActive(true) here — it's already true and causes
      // unnecessary re-renders. Only set if it was false.
      if (!uvcActive) setUvcActive(true)
    } else {
      // review / result / error — sembunyikan TextureView supaya WebView composite terlihat
      try { uvc.hidePreview({}).catch(() => {}) } catch (e) {}
      document.body.classList.remove('aray-uvc-active')
      // v4.7.90: DON'T setUvcActive(false) — this breaks hardware shutter re-detection
      // when returning to preview. UVC camera is still open, just hidden.
      // Only hide visually, keep uvcActive=true for detection logic.
    }
  }, [phase])

  // v4.7.57: Sync TextureView aspect ratio with selected aspect ratio.
  // FIXED: Previously set ratio to 0 (fill screen) — that caused the live view to
  // exceed the booth layout (fill entire screen behind top/bottom bars) and the
  // selected ratio had no effect on the live view.
  // Now: setAspectRatio is called with the selected ratio (e.g. 16,9 for 16:9).
  // AutoFitTextureView constrains itself to that ratio, centered in the screen.
  // The native plugin stores targetAspectRatio and applies it when the AutoFitTextureView
  // is created (async), so even if setAspectRatio is called before textureView exists,
  // the ratio will be applied.
  // Retry logic: call setAspectRatio 3x with delay to handle async textureView creation.
  useEffect(() => {
    const uvc = getUVCCameraNative()
    // v4.7.94: Use uvcActive state (not ref) so effect re-runs when uvcActive changes.
    // Also re-run when currentAspectRatio changes — user may change ratio while UVC active.
    if (!uvc || !uvcActive) return
    const dims = aspectDims[currentAspectRatio] || aspectDims['9:16']

    const applyRatio = async (attempt: number) => {
      try {
        const result: any = await uvc.setAspectRatio({ width: dims.w, height: dims.h })
        console.log(`[ARAY] UVC setAspectRatio attempt ${attempt}: ${currentAspectRatio} → ${dims.w}x${dims.h} (ratio=${result?.ratio}, textureViewExists=${result?.textureViewExists})`)
        // If textureView didn't exist yet, retry after delay
        if (!result?.textureViewExists && attempt < 3) {
          await new Promise(r => setTimeout(r, 500))
          applyRatio(attempt + 1)
        }
      } catch (e: any) {
        console.warn(`[ARAY] UVC setAspectRatio attempt ${attempt} failed:`, e)
        if (attempt < 3) {
          await new Promise(r => setTimeout(r, 500))
          applyRatio(attempt + 1)
        }
      }
    }
    applyRatio(1)
  }, [currentAspectRatio, uvcActive])

  // v4.7.61: Poll UVC camera until it's actually streaming frames.
  // UVC camera takes 1-3s to initialize (USB permission → open → setPreviewSize →
  // startPreview). During that time, TextureView is blank. This effect polls
  // capturePhoto every 500ms until it returns a valid base64 → preview is ready.
  // Shows "Camera starting..." overlay while polling.
  useEffect(() => {
    if (!uvcActive) {
      uvcPreviewReadyRef.current = false
      setUvcPreviewReady(false)
      return
    }
    const uvc = getUVCCameraNative()
    if (!uvc) return

    let cancelled = false
    let attempts = 0
    const maxAttempts = 20  // 20 × 500ms = 10s max wait

    const poll = async () => {
      while (!cancelled && attempts < maxAttempts && !uvcPreviewReadyRef.current) {
        attempts++
        try {
          const result: any = await uvc.capturePhoto({})
          if (cancelled) break
          const base64 = result?.base64
          if (base64 && base64.length > 1000) {
            // Valid frame received — preview is streaming
            uvcPreviewReadyRef.current = true
            setUvcPreviewReady(true)
            // v4.7.62: Re-call showPreview to ensure TextureView is VISIBLE.
            // The phase effect may have called showPreview before textureContainer
            // was created (async). Now that we have a valid frame, the container
            // exists — make it visible.
            try { await uvc.showPreview({}) } catch (e) {
              console.warn('[ARAY] UVC showPreview after ready failed:', e)
            }
            console.log(`[ARAY] UVC preview ready after ${attempts} attempts (~${attempts * 500}ms)`)
            return
          }
        } catch (e) {
          // Expected during initialization — keep polling
        }
        await new Promise(r => setTimeout(r, 500))
      }
      if (!cancelled && !uvcPreviewReadyRef.current) {
        console.warn(`[ARAY] UVC preview not ready after ${maxAttempts} attempts`)
      }
    }
    poll()

    return () => { cancelled = true }
  }, [uvcActive])

  // Palm trigger v3: MediaPipe Hands (Saatiril-Andro port)
  // Flow: hand appear → 500ms sustain → "confirmed" → hand leaves → START TIMER
  // v4.3.7: Palm trigger aktif di BOTH photo dan video mode (sebelumnya photo only)
  // v4.7.69: CRITICAL FIX — palm trigger was broken by infinite loop (palmStatus in deps).
  // v4.7.70: UVC SUPPORT — palm trigger now works with USB capture cards!
  //   MediaPipe needs an image source. For HP camera, we pass <video> element.
  //   For UVC, there's no <video> stream (preview is native TextureView).
  //   Solution: create a hidden canvas, capture UVC frames to it via capturePhoto(),
  //   pass canvas to PalmTrigger. MediaPipe accepts canvas elements.
  //   Capture loop runs at ~5fps (200ms interval) — enough for hand detection,
  //   keeps native Bitmap allocation low (5 per second, recycled).
  useEffect(() => {
    if (phase !== 'preview' || !settings?.palm_trigger || isRecording) {
      if (palmTriggerRef.current) {
        palmTriggerRef.current.dispose?.()
        palmTriggerRef.current = null
      }
      setPalmTriggerActive(false)
      setPalmState('none')
      return
    }
    // v4.7.92: RE-ENABLED palm trigger for UVC — using time-sliced capturePhoto.
    // v4.7.97: Palm trigger gets LOWER priority — if lock not available immediately,
    // skip this frame entirely (don't wait). Shutter monitor gets priority.
    // Palm trigger at 2fps with skip-on-busy = minimal impact on shutter detection.

    let cancelled = false
    let retryTimer: ReturnType<typeof setTimeout> | null = null
    let attempts = 0
    let started = false
    // v4.7.70: UVC canvas + capture loop
    let uvcCanvas: HTMLCanvasElement | null = null
    let uvcCaptureLoop: Promise<void> | null = null
    let uvcCapturing = false

    const startPalmTrigger = async () => {
      if (cancelled || started) return
      if (isRecording) return
      console.log('[Booth] Palm: startPalmTrigger called', { uvcActive, uvcPreviewReady: uvcPreviewReadyRef.current })

      // v4.7.70: For UVC, create a hidden canvas and start capture loop.
      // For HP camera, use the <video> element directly.
      let imageSource: HTMLVideoElement | HTMLCanvasElement

      if (uvcActive) {
        // UVC path: create canvas, start frame capture loop
        const uvcPlugin = getUVCCameraNative()
        if (!uvcPlugin) {
          console.warn('[Booth] Palm: UVC active but plugin not available')
          return
        }
        if (!uvcPreviewReadyRef.current) {
          attempts++
          if (attempts > 50) { console.warn('[Booth] Palm: UVC preview not ready after 50 attempts'); return }
          retryTimer = setTimeout(startPalmTrigger, 200)
          return
        }
        // Create hidden canvas (320x240 — enough for hand detection, saves memory)
        uvcCanvas = document.createElement('canvas')
        uvcCanvas.width = 320
        uvcCanvas.height = 240
        const uvcCtx = uvcCanvas.getContext('2d')
        if (!uvcCtx) { console.warn('[Booth] Palm: UVC canvas context failed'); return }
        // Fill black initially
        uvcCtx.fillStyle = '#000000'
        uvcCtx.fillRect(0, 0, 320, 240)
        imageSource = uvcCanvas

        // Start capture loop — draws UVC frames to canvas at ~5fps
        uvcCapturing = true
        uvcCaptureLoop = (async () => {
          while (uvcCapturing && !cancelled) {
            try {
              // v4.7.97: Skip-on-busy — if lock not available, skip this frame.
              // Shutter monitor gets priority. Don't wait (was 50ms wait before).
              if (!acquireCaptureLock()) {
                await new Promise(r => setTimeout(r, 1000))
                continue
              }
              const result: any = await uvcPlugin.capturePhoto({})
              releaseCaptureLock()
              if (!uvcCapturing || cancelled) break
              const base64 = result?.base64
              if (base64) {
                // Load as Image, draw to small canvas
                const img = new Image()
                img.onload = () => {
                  if (!uvcCapturing || cancelled) return
                  if (uvcCtx) {
                    // Cover-fit the UVC frame to 320x240
                    const ir = img.width / img.height
                    const cr = 320 / 240
                    let sx = 0, sy = 0, sw = img.width, sh = img.height
                    if (ir > cr) { sw = img.height * cr; sx = (img.width - sw) / 2 }
                    else { sh = img.width / cr; sy = (img.height - sh) / 2 }
                    uvcCtx.drawImage(img, sx, sy, sw, sh, 0, 0, 320, 240)
                  }
                }
                img.src = `data:image/jpeg;base64,${base64}`
              }
            } catch (e) {
              // Expected — keep polling
            }
            // v4.7.92: 500ms interval (2fps) — slower than before (was 200ms/5fps)
            // to reduce competition with hardware shutter monitor.
            // 2fps is enough for palm detection (hand hold = 500ms+).
            await new Promise(r => setTimeout(r, 1000))
          }
        })()
        console.log('[Booth] Palm: UVC canvas capture loop started (2fps)')
      } else {
        // HP camera path: use <video> element
        const video = videoRef.current
        if (!video) {
          attempts++
          if (attempts > 50) { console.warn('[Booth] Palm: video not available after 50 attempts'); return }
          retryTimer = setTimeout(startPalmTrigger, 100)
          return
        }
        if (video.videoWidth === 0 || video.readyState < 2) {
          attempts++
          if (attempts > 50) { console.warn('[Booth] Palm: video not ready after 50 attempts'); return }
          retryTimer = setTimeout(startPalmTrigger, 100)
          return
        }
        imageSource = video
      }

      if (isRecording || cancelled) return
      started = true

      if (!palmTriggerRef.current) {
        palmTriggerRef.current = new PalmTrigger()
      }
      const pt = palmTriggerRef.current

      // Wire callbacks
      await pt.start(imageSource, settings.palm_trigger_sensitivity || 0.6, {
        onPalmConfirmed: () => {
          console.log('[Booth] Palm confirmed — waiting for hand to leave')
        },
        onPalmLeft: () => {
          setHidePalmTrigger(true)
          setPalmState('triggered')
          setPalmTriggerActive(false)
          if (palmTriggerRef.current) {
            palmTriggerRef.current.dispose?.()
            palmTriggerRef.current = null
          }
          setPhase('countdown')
          runCountdownRef.current()
        },
        onStateChange: (newState) => {
          setPalmState(newState)
        },
        onStatusChange: (newStatus, err) => {
          setPalmStatus(newStatus)
          setPalmError(err ?? null)
          if (newStatus === 'error') {
            console.warn('[Booth] Palm trigger error:', err)
          }
        },
        onDebug: (info) => {
          setPalmDebug({
            handDetected: info.handDetected,
            landmarkCount: info.landmarkCount,
            openPalm: info.openPalm,
            fingerStatus: info.fingerStatus
          })
        }
      })

      if (!cancelled) {
        setPalmTriggerActive(true)
        console.log(`[Booth] Palm trigger v3 activated (${uvcActive ? 'UVC canvas 2fps' : 'HP video'})`)
      } else {
        console.warn('[Booth] Palm trigger start cancelled before activation')
      }
    }

    startPalmTrigger()

    return () => {
      cancelled = true
      // v4.7.70: Stop UVC capture loop
      uvcCapturing = false
      if (retryTimer) clearTimeout(retryTimer)
      if (palmTriggerRef.current) {
        palmTriggerRef.current.dispose?.()
        palmTriggerRef.current = null
        setPalmTriggerActive(false)
        setPalmState('none')
      }
    }
  }, [phase, mode, settings?.palm_trigger, settings?.palm_trigger_sensitivity, isRecording, uvcActive])

  // v4.7.75: Hardware Shutter Detection — uses capturePhoto() on slow interval.
  // Previous approaches (getBrightness with getBitmap, IFrameCallback) both caused
  // preview to go black. capturePhoto() is proven to work without breaking preview.
  // Sampling at 200ms (5fps) — catches 100-300ms blackout (1-2 dark samples).
  // capturePhoto does lock SurfaceTexture briefly, but at 200ms interval the preview
  // has time to render between calls.
  const hardwareShutterCooldownRef = useRef<number>(0)
  // v4.7.83: Shutter ready indicator state for operator feedback
  const [shutterReady, setShutterReady] = useState(true)
  const [shutterCooldownProgress, setShutterCooldownProgress] = useState(0)  // 0-100
  // v4.7.84: DSLR OSD warning dismiss state
  const [osdWarningDismissed, setOsdWarningDismissed] = useState(false)

  useEffect(() => {
    if (phase !== 'preview' || !settings?.hardware_shutter || !uvcActive || isRecording) {
      return
    }

    const uvcPlugin = getUVCCameraNative()
    if (!uvcPlugin) return
    if (!uvcPreviewReadyRef.current) return

    let cancelled = false
    let monitoring = true
    let brightnessHistory: number[] = []
    const HISTORY_SIZE = 5
    let dipDetectedTime = 0  // v4.7.88: track when dip was detected for timeout

    // v4.7.78: Sensitivity-based thresholds + Auto mode for beginners
    const sensitivity = settings?.hardware_shutter_sensitivity || 'auto'
    const BLACKOUT_THRESHOLD = sensitivity === 'high' ? 0.70 : sensitivity === 'low' ? 0.40 : 0.60
    const MIN_AVG_BRIGHTNESS = 20
    const COOLDOWN_MS = 1500
    let lastBrightness = -1
    let dipDetected = false
    let dipBrightness = 0
    let lastFrameData: Uint8ClampedArray | null = null
    let pixelChangeHistory: number[] = []
    const PIXEL_CHANGE_SIZE = 5

    // v4.7.90: Reset all detection state when effect starts (re-entering preview).
    // This ensures shutter detection works on EVERY preview entry, not just first.
    // Previously: dipDetected could be stuck true from previous trigger, blocking new detections.
    dipDetected = false
    lastBrightness = -1
    lastFrameData = null
    pixelChangeHistory = []
    hardwareShutterCooldownRef.current = 0  // reset cooldown so detection starts immediately
    setShutterReady(true)  // start in ready state

    // v4.7.87: SIMPLIFIED — no more waitForRecoveryAndTrigger.
    // That function called capturePhoto() in a loop which locked SurfaceTexture
    // and caused black screen + broke preview after multiple presses.
    // Now: detect blackout -> trigger countdown IMMEDIATELY. Countdown (3s/5s)
    // gives natural time for mirror to come back down. By the time captureFrame
    // runs (after countdown), mirror is already down -> photo is not black.
    // For Manual (0s) mode: captureFrame runs immediately — DSLR mirror cycle
    // is ~200-500ms, capturePhoto takes ~100ms, so by the time it returns the
    // mirror is usually back. If still dark, photo will be dark but that's a
    // tradeoff for instant capture.

    // v4.7.83: Cooldown progress timer — shows operator when next shutter is ready
    let cooldownTimer: ReturnType<typeof setInterval> | null = null
    let cooldownTimeout: ReturnType<typeof setTimeout> | null = null
    const startCooldownIndicator = (durationMs: number) => {
      setShutterReady(false)
      setShutterCooldownProgress(0)
      const startTime = Date.now()
      if (cooldownTimer) clearInterval(cooldownTimer)
      if (cooldownTimeout) clearTimeout(cooldownTimeout)
      cooldownTimer = setInterval(() => {
        const elapsed = Date.now() - startTime
        const progress = Math.min(100, (elapsed / durationMs) * 100)
        setShutterCooldownProgress(progress)
        if (progress >= 100) {
          if (cooldownTimer) { clearInterval(cooldownTimer); cooldownTimer = null }
          setShutterReady(true)
          setShutterCooldownProgress(100)
          console.log('[Booth] Shutter ready for next capture')
        }
      }, 50)
      // v4.7.86: Safety net — force ready after durationMs + 500ms
      // Prevents indicator from getting stuck if interval misses
      cooldownTimeout = setTimeout(() => {
        if (cooldownTimer) { clearInterval(cooldownTimer); cooldownTimer = null }
        setShutterReady(true)
        setShutterCooldownProgress(100)
        console.log('[Booth] Shutter ready (safety timeout)')
      }, durationMs + 500)
    }

    // Small canvas for brightness sampling
    const sampleCanvas = document.createElement('canvas')
    sampleCanvas.width = 32
    sampleCanvas.height = 32
    const sampleCtx = sampleCanvas.getContext('2d', { willReadFrequently: true })
    if (!sampleCtx) return

    const monitorLoop = async () => {
      while (monitoring && !cancelled) {
        // v4.7.84: Reduced cooldown check — was blocking detection even when indicator
        // said "ready". Now only blocks for 400ms (enough to prevent double-trigger
        // from same shutter event, but doesn't block next legitimate press).
        try {
          const result: any = await uvcPlugin.capturePhoto({})
          if (!monitoring || cancelled) break
          const base64 = result?.base64
          if (!base64) continue

          // Calculate brightness + pixel change from JPEG
          const { brightness, pixelChange } = await new Promise<{brightness: number, pixelChange: number}>((resolve) => {
            const img = new Image()
            img.onload = () => {
              try {
                sampleCtx.drawImage(img, 0, 0, 32, 32)
                const imageData = sampleCtx.getImageData(0, 0, 32, 32)
                const data = imageData.data
                let sum = 0
                for (let i = 0; i < data.length; i += 4) {
                  sum += 0.299 * data[i] + 0.587 * data[i + 1] + 0.114 * data[i + 2]
                }
                const brightness = sum / (data.length / 4)

                // v4.7.78: Calculate pixel change vs last frame
                let pixelChange = 0
                if (lastFrameData && lastFrameData.length === data.length) {
                  let diffSum = 0
                  let count = 0
                  // Sample every 4th pixel for speed (8x8 = 64 samples)
                  for (let i = 0; i < data.length; i += 16) {
                    const dr = Math.abs(data[i] - lastFrameData[i])
                    const dg = Math.abs(data[i + 1] - lastFrameData[i + 1])
                    const db = Math.abs(data[i + 2] - lastFrameData[i + 2])
                    diffSum += (dr + dg + db) / 3
                    count++
                  }
                  pixelChange = diffSum / count
                }
                lastFrameData = new Uint8ClampedArray(data)
                resolve({ brightness, pixelChange })
              } catch { resolve({ brightness: -1, pixelChange: 0 }) }
            }
            img.onerror = () => resolve({ brightness: -1, pixelChange: 0 })
            img.src = `data:image/jpeg;base64,${base64}`
          })

          if (brightness < 0) continue

          // v4.7.78: AUTO mode — smart detection combining brightness dip + pixel change.
          // This works with AF cameras (ripples), auto exposure (gradual changes), beginners.
          // Algorithm:
          // 1. Track pixel change history (rolling 5 frames)
          // 2. If current pixel change > 3x average AND brightness dropped >20% → shutter
          //    (mirror flip causes massive pixel change + brightness dip simultaneously)
          // 3. This is more reliable than brightness-only for Auto mode cameras
          if (sensitivity === 'auto') {
            pixelChangeHistory.push(pixelChange)
            if (pixelChangeHistory.length > PIXEL_CHANGE_SIZE) pixelChangeHistory.shift()

            if (pixelChangeHistory.length >= 3) {
              const prevChanges = pixelChangeHistory.slice(0, -1)
              const avgChange = prevChanges.reduce((a, b) => a + b, 0) / prevChanges.length
              // Pixel change spike: current change > 3x average (mirror flip = huge change)
              // AND brightness dipped >20% from last frame
              if (pixelChange > avgChange * 3 && pixelChange > 30 &&
                  lastBrightness > MIN_AVG_BRIGHTNESS && brightness < lastBrightness * 0.80) {
                console.log(`[Booth] Hardware shutter (auto mode)! pixelChange=${pixelChange.toFixed(0)} (avg=${avgChange.toFixed(0)}), brightness ${lastBrightness.toFixed(0)}→${brightness.toFixed(0)}`)
                // v4.7.87: Direct trigger — countdown gives time for mirror recovery
                hardwareShutterCooldownRef.current = Date.now()
                setShutterReady(false)
                setShutterCooldownProgress(50)
                setHidePalmTrigger(true)
                setPalmState('triggered')
                setPalmTriggerActive(false)
                if (palmTriggerRef.current) { palmTriggerRef.current.dispose?.(); palmTriggerRef.current = null }
                setPhase('countdown')
                runCountdownRef.current()
                dipDetected = false
                pixelChangeHistory = []
                startCooldownIndicator(1500)
                await new Promise(r => setTimeout(r, 100))
                continue
              }
            }
            // In auto mode, also still do the dip-recovery + rolling avg checks below
          }

          // v4.7.77: DIP-RECOVERY detection — if previous frame was a dip (dark)
          // and current frame recovered to normal → brief blackout confirmed → trigger.
          // This catches blackouts so short we only caught ONE dark frame.
          if (dipDetected && brightness > dipBrightness * 1.5 && brightness > MIN_AVG_BRIGHTNESS) {
            console.log(`[Booth] Hardware shutter (dip recovery)! dip=${dipBrightness.toFixed(0)} → recovered=${brightness.toFixed(0)}`)
            // v4.7.82: Dip already recovered — trigger directly (mirror already back)
            hardwareShutterCooldownRef.current = Date.now()
            setHidePalmTrigger(true)
            setPalmState('triggered')
            setPalmTriggerActive(false)
            if (palmTriggerRef.current) {
              palmTriggerRef.current.dispose?.()
              palmTriggerRef.current = null
            }
            setPhase('countdown')
            runCountdownRef.current()
            dipDetected = false
            startCooldownIndicator(1500)  // v4.7.83: show ready indicator
            await new Promise(r => setTimeout(r, 1000))
            continue
          }

          // v4.7.77: FAST DROP detection with sensitivity-based threshold
          // 'high' sensitivity: trigger on 30% drop (catches quick shutter presses)
          // 'medium': trigger on 40% drop
          // 'low': trigger on 60% drop (only long blackouts)
          if (lastBrightness > MIN_AVG_BRIGHTNESS && brightness < lastBrightness * (1 - BLACKOUT_THRESHOLD)) {
            // For HIGH sensitivity: trigger immediately (don't wait for recovery)
            if (sensitivity === 'high') {
              console.log(`[Booth] Hardware shutter (high sens immediate)! ${lastBrightness.toFixed(0)} → ${brightness.toFixed(0)}`)
              // v4.7.87: Direct trigger — countdown gives time for mirror recovery
              hardwareShutterCooldownRef.current = Date.now()
              setShutterReady(false)
              setShutterCooldownProgress(50)
              setHidePalmTrigger(true)
              setPalmState('triggered')
              setPalmTriggerActive(false)
              if (palmTriggerRef.current) { palmTriggerRef.current.dispose?.(); palmTriggerRef.current = null }
              setPhase('countdown')
              runCountdownRef.current()
              dipDetected = false
              startCooldownIndicator(1500)
              await new Promise(r => setTimeout(r, 100))
              continue
            }

            // For MEDIUM/LOW: mark as dip, wait for recovery (confirms real blackout)
            dipDetected = true
            dipBrightness = brightness
            dipDetectedTime = Date.now()  // v4.7.88: track for timeout
            console.log(`[Booth] Dip detected: ${lastBrightness.toFixed(0)} → ${brightness.toFixed(0)} (waiting for recovery)`)
          }

          // v4.7.88: Dip timeout — if dip was detected >500ms ago and no recovery,
          // clear it. Prevents dipDetected from blocking new detections.
          if (dipDetected && dipDetectedTime > 0 && Date.now() - dipDetectedTime > 500) {
            console.log('[Booth] Dip timeout — clearing (no recovery in 500ms)')
            dipDetected = false
          }

          // Also check against rolling average (catches gradual dimming)
          brightnessHistory.push(brightness)
          if (brightnessHistory.length > HISTORY_SIZE) brightnessHistory.shift()
          lastBrightness = brightness

          if (brightnessHistory.length >= 3) {
            const prevSamples = brightnessHistory.slice(0, -1)
            const avgBrightness = prevSamples.reduce((a, b) => a + b, 0) / prevSamples.length

            if (avgBrightness > MIN_AVG_BRIGHTNESS && brightness < avgBrightness * (1 - BLACKOUT_THRESHOLD)) {
              console.log(`[Booth] Hardware shutter (avg drop)! brightness=${brightness.toFixed(0)}, avg=${avgBrightness.toFixed(0)}`)
              // v4.7.87: Direct trigger — countdown gives time for mirror recovery
              hardwareShutterCooldownRef.current = Date.now()
              setShutterReady(false)
              setShutterCooldownProgress(50)
              setHidePalmTrigger(true)
              setPalmState('triggered')
              setPalmTriggerActive(false)
              if (palmTriggerRef.current) { palmTriggerRef.current.dispose?.(); palmTriggerRef.current = null }
              setPhase('countdown')
              runCountdownRef.current()
              dipDetected = false
              startCooldownIndicator(1500)
              await new Promise(r => setTimeout(r, 100))
              continue
            }
          }
        } catch (e) {
          // Expected — keep polling
        }
        // v4.7.76: No extra delay — capturePhoto itself is the delay (~50-100ms).
        // This gives ~10-15fps polling, much faster than before (was ~3fps).
      }
    }
    monitorLoop()
    console.log('[Booth] Hardware shutter detection started (fast polling mode)')

    return () => {
      cancelled = true
      monitoring = false
      if (cooldownTimer) { clearInterval(cooldownTimer); cooldownTimer = null }
      if (cooldownTimeout) { clearTimeout(cooldownTimeout); cooldownTimeout = null }
      setShutterReady(true)
      setShutterCooldownProgress(0)
      console.log('[Booth] Hardware shutter detection stopped')
    }
  }, [phase, settings?.hardware_shutter, uvcActive, isRecording])

  // No active event
  if (!activeEvent) {
    return (
      <div className="h-full flex items-center justify-center p-8">
        <div className="text-center max-w-md">
          <ArayLogo size="md" showTagline={false} className="mb-6 opacity-60" />
          <h2 className="text-xl font-semibold mb-2">No event selected</h2>
          <p className="text-silver-400 text-sm mb-6">
            Create an event first to start the booth. Every capture belongs to an event so we can
            keep your memories organized.
          </p>
          <ArayButton variant="gold" onClick={() => navigate('/events')}>
            Go to Events
          </ArayButton>
        </div>
      </div>
    )
  }

  return (
    <div className={`h-full w-full relative overflow-hidden ${uvcActive || ptpLiveViewActive ? (uvcActive ? 'bg-transparent' : 'bg-black') : 'bg-black'}`}>
      <canvas
        ref={canvasRef}
        className={
          // v4.8.0: When PTP live view is active, the canvas is the primary preview surface
          // (PTPCameraNative native loop draws here — every 'liveViewFrame' event
          // from startLiveView() is drawn at up to ~25-40fps). Otherwise hidden —
          // getUserMedia path draws on-demand only at capture time.
          ptpLiveViewActive
            ? `absolute inset-0 w-full h-full object-contain ${mirror ? 'scale-x-[-1]' : ''}`
            : 'hidden'
        }
        style={{
          filter: activeFilter.css,
          aspectRatio: currentAspectRatio.replace(':', ' / '),
          maxWidth: '100%',
          maxHeight: '100%'
        }}
      />

      {/* Camera video — ALWAYS rendered (for getUserMedia path).
          v4.7.52: When UVC active, hide the <video> element entirely.
          v4.8.0: When PTP live view is active, hide <video> — canvas takes over.
          v4.7.96: Video maintains aspect ratio — object-contain for letterbox, not object-cover.
          In landscape, video centered with letterbox bars if ratio differs from screen. */}
      <div className={`absolute inset-0 flex items-center justify-center overflow-hidden ${uvcActive ? 'bg-transparent' : 'bg-black'}`}>
        <video
          ref={videoRef}
          autoPlay
          playsInline
          muted
          className={`object-cover ${mirror ? 'scale-x-[-1]' : ''} ${
            uvcActive || ptpLiveViewActive ? 'hidden' : (phase === 'preview' || phase === 'countdown' || phase === 'flash' || phase === 'greeting' ? 'opacity-100' : 'opacity-0 pointer-events-none')
          }`}
          style={{
            filter: activeFilter.css,
            aspectRatio: currentAspectRatio.replace(':', ' / '),
            maxWidth: '100%',
            maxHeight: '100%',
            width: (currentAspectRatio === '9:16') ? 'auto' : '100%',
            height: (currentAspectRatio === '9:16') ? '100%' : 'auto'
          }}
        />
      </div>

      {/* Flash overlay */}
      <AnimatePresence>
        {lastFlash && (
          <motion.div
            initial={{ opacity: 0.95 }}
            animate={{ opacity: 0 }}
            exit={{ opacity: 0 }}
            transition={{ duration: 0.22 }}
            className="absolute inset-0 bg-white pointer-events-none z-30"
          />
        )}
      </AnimatePresence>

      {/* Top bar — hidden saat fullscreenBooth ATAU kiosk mode.
          v4.7.94: Responsive — compact on small screens, full on tablets.
          flex-wrap ensures buttons don't overlap on any screen size. */}
      {!fullscreenBooth && !settings?.kiosk_mode && (
        <div className="absolute top-0 left-0 right-0 z-20 p-2 sm:p-3 md:p-5 flex items-start justify-between gap-2 bg-gradient-to-b from-black/60 to-transparent" style={{ paddingTop: 'calc(env(safe-area-inset-top) + 0.5rem)' }}>
          <button
            onClick={() => {
              navigate('/dashboard')
            }}
            className="text-silver-300 hover:text-white flex items-center gap-1 text-xs sm:text-sm min-h-[44px] shrink-0"
          >
            <ChevronLeft className="w-4 h-4 sm:w-5 sm:h-5" />
            <span className="hidden sm:inline">Exit Booth</span>
          </button>
          <div className="flex items-center gap-1.5 sm:gap-2 md:gap-3 flex-wrap justify-end">
            <ArayBadge variant="purple" className="text-[10px] sm:text-xs">{activeEvent.code}</ArayBadge>
            {/* v4.6.5: Quick camera controls — switch front/back + mirror toggle */}
            {!uvcActive && (
            <button
              onClick={() => switchCameraRef.current()}
              title={`Switch to ${settings?.camera_facing === 'user' ? 'back' : 'front'} camera`}
              className="w-8 h-8 sm:w-9 sm:h-9 md:w-10 md:h-10 rounded-full bg-black/40 hover:bg-purple-haze-500/30 border border-silver-300/20 flex items-center justify-center transition-all min-h-[44px] shrink-0"
            >
              <SwitchCamera className="w-3.5 h-3.5 sm:w-4 sm:h-4 text-silver-200" />
            </button>
            )}
            <button
              onClick={async () => {
                await enumerateCameras()
                setShowCameraSelector(!showCameraSelector)
              }}
              title="Pilih kamera"
              className="w-8 h-8 sm:w-9 sm:h-9 md:w-10 md:h-10 rounded-full bg-black/40 hover:bg-purple-haze-500/30 border border-silver-300/20 flex items-center justify-center transition-all min-h-[44px] shrink-0"
            >
              <Camera className="w-3.5 h-3.5 sm:w-4 sm:h-4 text-silver-200" />
            </button>
            <button
              onClick={toggleMirror}
              title={mirror ? 'Mirror: ON' : 'Mirror: OFF'}
              className={`w-8 h-8 sm:w-9 sm:h-9 md:w-10 md:h-10 rounded-full border flex items-center justify-center transition-all min-h-[44px] shrink-0 ${
                mirror
                  ? 'bg-purple-haze-500/40 border-purple-haze-400/50 text-purple-haze-100'
                  : 'bg-black/40 hover:bg-silver-200/10 border-silver-300/20 text-silver-400'
              }`}
            >
              <FlipHorizontal className="w-3.5 h-3.5 sm:w-4 sm:h-4" />
            </button>
            <button
              onClick={() => updateSettings({ palm_trigger: !settings?.palm_trigger })}
              title={settings?.palm_trigger ? 'Palm: ON' : 'Palm: OFF'}
              className={`w-8 h-8 sm:w-9 sm:h-9 md:w-10 md:h-10 rounded-full border flex items-center justify-center transition-all min-h-[44px] shrink-0 ${
                settings?.palm_trigger
                  ? 'bg-gold-400/30 border-gold-300/50 text-gold-200'
                  : 'bg-black/40 hover:bg-silver-200/10 border-silver-300/20 text-silver-500'
              }`}
            >
              <Hand className="w-3.5 h-3.5 sm:w-4 sm:h-4" />
            </button>
            <select
              value={settings?.booth_countdown_seconds ?? 3}
              onChange={(e) => updateSettings({ booth_countdown_seconds: parseInt(e.target.value, 10) })}
              title="Countdown time"
              className="w-8 h-8 sm:w-9 sm:h-9 md:w-10 md:h-10 rounded-full bg-black/40 border border-silver-300/20 text-silver-200 text-[10px] sm:text-xs text-center cursor-pointer min-h-[44px] appearance-none pl-0.5 shrink-0"
              style={{ textAlignLast: 'center' }}
            >
              <option value={0}>M</option>
              <option value={3}>3s</option>
              <option value={5}>5s</option>
              <option value={7}>7s</option>
              <option value={10}>10s</option>
            </select>
          </div>
        </div>
      )}

      {/* v4.7.84: DSLR OSD warning — dismissible banner when UVC active.
          Reminds operator to disable Info Overlay on DSLR (date/time/ISO/battery showing in live view). */}
      {uvcActive && phase === 'preview' && !osdWarningDismissed && (
        <div className="absolute top-16 left-3 right-3 z-40 flex items-start gap-2 p-2.5 rounded-xl bg-red-900/80 backdrop-blur-sm border border-red-500/30">
          <AlertTriangle className="w-4 h-4 text-red-300 shrink-0 mt-0.5" />
          <div className="flex-1 text-xs text-red-100 leading-relaxed">
            <strong>Info DSLR terlihat di live view?</strong> Matikan overlay di DSLR:
            tekan tombol <strong>INFO</strong> atau <strong>DISP</strong> sampai bersih.
            Hanya tampilkan lensa view saja.
          </div>
          <button
            onClick={() => setOsdWarningDismissed(true)}
            className="shrink-0 w-6 h-6 rounded-full bg-red-500/20 hover:bg-red-500/40 flex items-center justify-center"
          >
            <X className="w-3 h-3 text-red-200" />
          </button>
        </div>
      )}

      {/* v4.7.89: Shutter Ready Indicator — minimal dot only, top-right corner.
          No text, no progress bar — just a small colored dot:
          green = ready, gold spinning = processing.
          Positioned at top-right so it doesn't interfere with camera view. */}
      {settings?.hardware_shutter && uvcActive && phase === 'preview' && (
        <div className="absolute top-14 right-3 z-30">
          {shutterReady ? (
            <div className="w-3 h-3 rounded-full bg-green-500 shadow-sm shadow-green-500/50" />
          ) : (
            <div className="w-3 h-3 border-2 border-gold-300/30 border-t-gold-300 rounded-full animate-spin" />
          )}
        </div>
      )}

      {/* v4.7.41: Camera device selector dropdown */}
      {showCameraSelector && phase === 'preview' && !fullscreenBooth && (
        <div className="absolute top-20 right-3 z-50 bg-surface-raised border border-silver-300/15 rounded-xl shadow-card p-2 max-w-[280px]">
          <div className="text-xs text-silver-500 px-2 py-1 mb-1">Pilih Kamera:</div>
          {videoDevices.length === 0 ? (
            <div className="text-xs text-silver-400 px-2 py-2">Tidak ada kamera ditemukan</div>
          ) : (
            videoDevices.map((device, idx) => {
              // v4.7.42: Cek apakah kamera ini adalah USB/external (dari Camera2Native)
              const nativeCam = nativeCameras.find((c:any) => c.id === device.deviceId)
              const isUSB = nativeCam?.isExternal
              return (
                <button
                  key={device.deviceId || idx}
                  onClick={async () => {
                    // v4.7.42: Jika USB camera, pakai Camera2Native
                    const cam2 = getCamera2Native();
                    if (isUSB && cam2) {
                      setUseNativeCamera2(true)
                      // Stop getUserMedia camera
                      stopCamera()
                      await new Promise(r => setTimeout(r, 200))
                      // Open via Camera2Native
                      await cam2.openCamera({ cameraId: device.deviceId })
                      console.log('[ARAY] Opened USB camera via Camera2Native:', device.label)
                    } else {
                      // Built-in camera: pakai getUserMedia
                      setUseNativeCamera2(false)
                      const cam2b = getCamera2Native();
                      if (cam2b) { try { await cam2b.closeCamera() } catch(e) {} }
                      setSelectedDeviceId(device.deviceId)
                      await updateSettings({ camera_device_id: device.deviceId })
                      stopCamera()
                      await new Promise(r => setTimeout(r, 200))
                      await startCamera()
                    }
                    setShowCameraSelector(false)
                  }}
                  className={`w-full text-left px-3 py-2 rounded-lg text-xs transition-all ${
                    selectedDeviceId === device.deviceId || settings?.camera_device_id === device.deviceId
                      ? 'bg-purple-haze-500/20 text-purple-haze-100'
                      : 'text-silver-300 hover:bg-silver-200/5'
                  }`}
                >
                  {device.label || `Kamera ${idx + 1}`}
                  {isUSB && <span className="text-gold-400 ml-1">USB</span>}
                </button>
              )
            })
          )}
          <button
            onClick={async () => {
              setSelectedDeviceId(null)
              await updateSettings({ camera_device_id: null })
              setShowCameraSelector(false)
              stopCamera()
              await new Promise(r => setTimeout(r, 200))
              await startCamera()
            }}
            className="w-full text-left px-3 py-2 rounded-lg text-xs text-silver-500 hover:bg-silver-200/5 mt-1 border-t border-silver-300/10 pt-2"
          >
            Auto (Front/Back)
          </button>
          <button
            onClick={() => setShowCameraSelector(false)}
            className="w-full text-center px-3 py-1.5 text-xs text-silver-600 hover:text-silver-400 mt-1"
          >
            Tutup
          </button>
        </div>
      )}

      {/* Fullscreen toggle button — kecil di pojok kanan atas.
          Saat fullscreen: button visible (untuk exit), klik → password modal.
          Saat normal: button visible (untuk enter fullscreen), klik → langsung fullscreen. */}
      <button
        onClick={() => {
          if (fullscreenBooth) {
            // Exit fullscreen — butuh password (jika diset)
            const pwd = settings?.booth_fullscreen_password
            if (pwd && pwd.length > 0) {
              setShowPasswordModal(true)
              setPasswordInput('')
              setPasswordError(false)
            } else {
              setFullscreenBooth(false)
            }
          } else {
            setFullscreenBooth(true)
          }
        }}
        className={`absolute top-3 right-3 z-50 w-9 h-9 rounded-full flex items-center justify-center transition-all ${
          fullscreenBooth
            ? 'bg-black/50 text-silver-300 hover:bg-black/70 hover:text-white opacity-60 hover:opacity-100'
            : 'bg-purple-haze-500/20 border border-purple-haze-500/30 text-purple-haze-200 hover:bg-purple-haze-500/30'
        }`}
        title={fullscreenBooth ? 'Exit fullscreen (butuh password)' : 'Fullscreen booth'}
      >
        {fullscreenBooth ? <X className="w-4 h-4" /> : <Maximize2 className="w-4 h-4" />}
      </button>

      {/* Password modal — untuk exit fullscreen */}
      <AnimatePresence>
        {showPasswordModal && (
          <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            className="fixed inset-0 z-[100] flex items-center justify-center bg-black/80 backdrop-blur-sm"
          >
            <motion.div
              initial={{ scale: 0.9, opacity: 0 }}
              animate={{ scale: 1, opacity: 1 }}
              exit={{ scale: 0.9, opacity: 0 }}
              className="bg-surface-raised border border-silver-300/15 rounded-2xl shadow-card p-6 w-full max-w-sm"
            >
              <h3 className="text-lg font-semibold mb-2 text-silver-100">Exit Fullscreen</h3>
              <p className="text-silver-400 text-sm mb-4">Masukkan password untuk keluar dari mode fullscreen.</p>
              <input
                type="password"
                autoFocus
                value={passwordInput}
                onChange={(e) => { setPasswordInput(e.target.value); setPasswordError(false) }}
                onKeyDown={(e) => {
                  if (e.key === 'Enter') {
                    if (passwordInput === (settings?.booth_fullscreen_password || 'aray')) {
                      setFullscreenBooth(false)
                      setShowPasswordModal(false)
                      setPasswordInput('')
                    } else {
                      setPasswordError(true)
                    }
                  }
                }}
                className={`aray-input w-full ${passwordError ? 'border-red-500' : ''}`}
                placeholder="Password"
              />
              {passwordError && (
                <p className="text-red-400 text-xs mt-2">Password salah</p>
              )}
              <div className="flex gap-2 mt-4">
                <ArayButton
                  variant="ghost"
                  className="flex-1"
                  onClick={() => { setShowPasswordModal(false); setPasswordInput(''); setPasswordError(false) }}
                >
                  Batal
                </ArayButton>
                <ArayButton
                  variant="gold"
                  className="flex-1"
                  onClick={() => {
                    if (passwordInput === (settings?.booth_fullscreen_password || 'aray')) {
                      setFullscreenBooth(false)
                      setShowPasswordModal(false)
                      setPasswordInput('')
                    } else {
                      setPasswordError(true)
                    }
                  }}
                >
                  Keluar
                </ArayButton>
              </div>
            </motion.div>
          </motion.div>
        )}
      </AnimatePresence>

      {/* v4.2.1: QR Code modal — untuk Share button.
          User scan QR → close → Done untuk kembali ke greeting. */}
      <AnimatePresence>
        {showQrModal && qrDataUrl && (
          <motion.div
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            className="fixed inset-0 z-[100] flex items-center justify-center bg-black/80 backdrop-blur-sm p-4"
            onClick={() => setShowQrModal(false)}
          >
            <motion.div
              initial={{ scale: 0.9, opacity: 0 }}
              animate={{ scale: 1, opacity: 1 }}
              exit={{ scale: 0.9, opacity: 0 }}
              onClick={(e) => e.stopPropagation()}
              className="bg-surface-raised border border-silver-300/15 rounded-2xl shadow-card p-6 w-full max-w-sm text-center"
            >
              <h3 className="text-lg font-semibold mb-2 text-silver-100">Scan QR Code</h3>
              <p className="text-silver-400 text-sm mb-4">
                Arahkan kamera HP ke QR code untuk mengakses link share.
              </p>
              <div className="bg-white rounded-xl p-4 inline-block mb-4">
                <img src={qrDataUrl} alt="QR Code" className="w-64 h-64" />
              </div>
              <div className="text-xs text-silver-500 font-mono break-all mb-4 px-4">
                {settings?.share_qr_link}
              </div>
              <ArayButton
                variant="gold"
                className="w-full"
                icon={<X className="w-4 h-4" />}
                onClick={() => setShowQrModal(false)}
              >
                Close
              </ArayButton>
            </motion.div>
          </motion.div>
        )}
      </AnimatePresence>

      {/* Phases */}
      <AnimatePresence mode="wait">
        {phase === 'greeting' && (
        <div className="absolute inset-0 z-10 flex flex-col items-center justify-center" style={{ animation: 'fadeIn 0.2s ease-out' }}>
            {/* v4.7.13: Simplified overlay — lighter for Android WebView performance
                v4.7.52: When UVC active, use lighter overlay (bg-surface-base/30) so the
                native TextureView camera preview is visible behind. When not UVC, use
                bg-surface-base/70 for darker background (getUserMedia video is the bg).
                v4.7.61: When UVC active but preview not ready, use DARK overlay so user
                doesn't see blank/white screen while camera initializes. */}
            <div className={`absolute inset-0 ${
              uvcActive
                ? (uvcPreviewReady ? 'bg-surface-base/30' : 'bg-surface-base/90')
                : 'bg-surface-base/70'
            }`} />
            {/* v4.7.61: "Camera starting..." overlay when UVC not ready yet.
                Shows spinner + text so user knows camera is loading, not broken. */}
            {uvcActive && !uvcPreviewReady && (
              <div className="relative z-20 text-center px-6">
                <div className="inline-block w-12 h-12 border-4 border-gold-300/30 border-t-gold-300 rounded-full animate-spin mb-4" />
                <p className="text-silver-200 text-lg font-medium mb-1">Memulai kamera USB...</p>
                <p className="text-silver-400 text-sm">Capture card butuh 1-3 detik untuk inisialisasi</p>
              </div>
            )}
            {(!uvcActive || uvcPreviewReady) && (
            <div className="relative z-10 text-center">
              <ArayLogo size="md" className="mb-6" />
              <p className="text-silver-300 text-lg italic mb-6">Let's make a memory.</p>

              {/* v4.6.4: Mode selector — hanya tampil jika booth_mode = 'combined'.
                  Photo only / Video only: mode sudah locked, selector hidden.
                  v4.7.55: Video mode RE-ENABLED for UVC — recording now works via
                  capturePhoto() frame capture loop → canvas → MediaRecorder. */}
              {showModeSelector && (
              <div className="mb-8 flex items-center justify-center gap-2">
                <button
                  onClick={() => setMode('photo')}
                  className={`flex items-center gap-2 px-5 py-2.5 rounded-xl text-sm font-medium border transition-all ${
                    mode === 'photo'
                      ? 'bg-purple-haze-500/25 border-purple-haze-500/40 text-purple-haze-100'
                      : 'bg-silver-200/5 border-silver-300/20 text-silver-400'
                  }`}
                >
                  <ImageIcon className="w-4 h-4" /> Photo
                </button>
                <button
                  onClick={() => setMode('video')}
                  className={`flex items-center gap-2 px-5 py-2.5 rounded-xl text-sm font-medium border transition-all ${
                    mode === 'video'
                      ? 'bg-purple-haze-500/25 border-purple-haze-500/40 text-purple-haze-100'
                      : 'bg-silver-200/5 border-silver-300/20 text-silver-400'
                  }`}
                >
                  <Video className="w-4 h-4" /> Video
                </button>
              </div>
              )}

              <ArayButton
                variant="gold"
                size="xl"
                icon={mode === 'video' ? <Video className="w-5 h-5" /> : <Sparkles className="w-5 h-5" />}
                onClick={async () => {
                  if (!streamRef.current && !uvcActiveRef.current && !ptpActiveRef.current) {
                    const ok = await startCamera()
                    if (!ok) return
                  }
                  setCapturedShots([])
                  setCurrentShot(1)
                  setCompositeUrl(null)
                  setCompositeMediaId(null)
                  ;(window as any).__aray_current_session_id = undefined
                  setHidePalmTrigger(false)
                  setPhase('preview')
                }}
                className="text-lg px-12 py-4"
              >
                LET'S YAP!
              </ArayButton>
            </div>
            )}
        </div>
      )}

      {phase === 'preview' && (
        <div className="absolute inset-0 z-10 flex flex-col items-center justify-end pb-12">
            {/* Shot progress (photo mode only) — hidden saat fullscreen booth saja.
                Kiosk mode tetap tampilkan (user perlu tahu progress). */}
            {mode === 'photo' && !fullscreenBooth && (
              <div className="absolute top-20 left-1/2 -translate-x-1/2 flex items-center gap-2">
                {Array.from({ length: totalShots }).map((_, i) => (
                  <div
                    key={i}
                    className={`w-3 h-3 rounded-full transition-all ${
                      i < currentShot - 1
                        ? 'bg-green-400'
                        : i === currentShot - 1
                          ? 'bg-gold-400 animate-pulse shadow-glow-gold'
                          : 'bg-silver-700'
                    }`}
                  />
                ))}
              </div>
            )}

            {/* Palm trigger v2 — Saatiril-style overlay */}
            {/* ═══ PALM TRIGGER OVERLAY (minimal — hanya hand outline di tengah) ═══ */}

            {/* Loading state — kecil di pojok, tidak mengganggu */}
            {phase === 'preview' && !isRecording && !hidePalmTrigger && palmTriggerActive && (palmStatus === 'loading_scripts' || palmStatus === 'loading_model') && (
              <div className="absolute bottom-4 left-4 z-20 flex items-center gap-2 bg-black/60 rounded-full px-3 py-1.5">
                <RefreshCw className="w-3 h-3 animate-spin text-purple-haze-200" />
                <span className="text-purple-haze-100 text-xs">
                  Loading...
                </span>
              </div>
            )}

            {/* Error state — kecil di pojok */}
            {phase === 'preview' && !isRecording && !hidePalmTrigger && palmTriggerActive && palmStatus === 'error' && (
              <div className="absolute bottom-4 left-4 z-20 flex items-center gap-2 bg-red-500/20 border border-red-500/40 rounded-full px-3 py-1.5">
                <AlertTriangle className="w-3 h-3 text-red-300" />
                <span className="text-red-100 text-xs">Palm error</span>
              </div>
            )}

            {/* CONFIRMED state: big "SIAP" overlay — pull hand away to trigger */}
            {phase === 'preview' && !isRecording && !hidePalmTrigger && palmTriggerActive && palmState === 'confirmed' && (
              <motion.div
                initial={{ opacity: 0, scale: 0.8 }}
                animate={{ opacity: 1, scale: 1 }}
                exit={{ opacity: 0, scale: 0.9 }}
                className="absolute inset-0 flex items-center justify-center pointer-events-none z-15"
              >
                <div className="text-center">
                  <motion.div
                    animate={{ scale: [1, 1.08, 1] }}
                    transition={{ duration: 1.2, repeat: Infinity, ease: 'easeInOut' }}
                    className="text-[64px] xs:text-[90px] sm:text-[120px] md:text-[180px] font-extrabold aray-gradient-text leading-none"
                    style={{ textShadow: '0 0 80px rgba(212, 175, 55, 0.7)' }}
                  >
                    SIAP
                  </motion.div>
                  <div className="text-silver-200 text-base sm:text-xl md:text-2xl font-semibold mt-2 sm:mt-4">
                    Tarik tangan untuk capture
                  </div>
                </div>
              </motion.div>
            )}

            {/* HAND GUIDE OVERLAY — tampil di none/searching/hand_detected.
                HANYA ini yang muncul di tengah. Tidak ada teks bahasa ganda.
                Outline ungu (cari) → hijau (hand_detected). */}
            {phase === 'preview' && !isRecording && !hidePalmTrigger && palmTriggerActive && (palmState === 'none' || palmState === 'searching' || palmState === 'hand_detected') &&
             palmStatus !== 'loading_scripts' && palmStatus !== 'loading_model' && palmStatus !== 'error' && (
              <div className="absolute inset-0 flex items-center justify-center pointer-events-none z-10">
                <div className="text-center">
                  <motion.svg
                    viewBox="0 0 200 220"
                    className="w-40 h-44 sm:w-56 sm:h-64 md:w-64 md:h-72 mx-auto drop-shadow-2xl"
                    animate={{
                      scale: palmState === 'hand_detected' ? [1, 1.05, 1] : [1, 1.03, 1],
                      opacity: palmState === 'hand_detected' ? 1 : [0.6, 0.9, 0.6]
                    }}
                    transition={{
                      duration: palmState === 'hand_detected' ? 0.8 : 2,
                      repeat: Infinity,
                      ease: 'easeInOut'
                    }}
                  >
                    <path
                      d="M 100 210 L 100 160 L 70 160 L 70 90 Q 70 80 80 80 Q 90 80 90 90 L 90 140 L 90 60 Q 90 50 100 50 Q 110 50 110 60 L 110 140 L 110 50 Q 110 40 120 40 Q 130 40 130 50 L 130 140 L 130 70 Q 130 60 140 60 Q 150 60 150 70 L 150 140 L 150 100 Q 150 90 158 90 Q 166 90 166 100 L 166 155 Q 166 170 156 180 L 130 200 Z"
                      fill="none"
                      stroke={palmState === 'hand_detected' ? '#22c55e' : '#a78bfa'}
                      strokeWidth="4"
                      strokeLinejoin="round"
                      strokeLinecap="round"
                      style={{
                        filter: palmState === 'hand_detected'
                          ? 'drop-shadow(0 0 20px rgba(34, 197, 94, 0.8))'
                          : 'drop-shadow(0 0 15px rgba(167, 139, 250, 0.5))',
                        transition: 'stroke 0.3s, filter 0.3s'
                      }}
                    />
                  </motion.svg>
                  {/* SATU teks singkat saja — ganti sesuai state */}
                  <div className="mt-2 sm:mt-4 text-silver-200 text-sm sm:text-base md:text-lg font-medium px-4">
                    {palmState === 'hand_detected' ? 'Tahan...' : 'Arahkan tangan ke layar, tahan, dan lepaskan'}
                  </div>
                </div>
              </div>
            )}

            {/* Video recording: no overlay (clean preview, auto-stop handles everything) */}

            {/* v4.5.3: Video recording indicator — overlay "RECORDING" yang jelas +
                big countdown timer di atas + REC badge + red border glow */}
            {mode === 'video' && isRecording && (
              <>
                {/* Big countdown timer di tengah atas */}
                <div className="absolute top-16 left-1/2 -translate-x-1/2 z-20 text-center pointer-events-none">
                  <motion.div
                    initial={{ scale: 0.8, opacity: 0 }}
                    animate={{ scale: 1, opacity: 1 }}
                    className={`text-[48px] xs:text-[72px] sm:text-[90px] md:text-[120px] font-extrabold leading-none ${
                      videoDuration - recordingTime <= 3
                        ? 'text-red-400'
                        : 'text-white'
                    }`}
                    style={{
                      textShadow: videoDuration - recordingTime <= 3
                        ? '0 0 40px rgba(239, 68, 68, 0.8)'
                        : '0 0 30px rgba(0, 0, 0, 0.8)'
                    }}
                  >
                    {videoDuration - recordingTime}
                  </motion.div>
                  <div className="text-2xl font-bold text-silver-300 mt-1">
                    {videoDuration - recordingTime <= 3 ? 'seconds left!' : 'seconds'}
                  </div>
                </div>

                {/* v4.5.9: "RECORDING" overlay di tengah bawah — pulse.
                    Hapus elapsed/total (sudah ada countdown di atas). */}
                <div className="absolute bottom-24 left-1/2 -translate-x-1/2 z-20 pointer-events-none">
                  <motion.div
                    initial={{ opacity: 0, y: 10 }}
                    animate={{ opacity: 1, y: 0 }}
                    className="flex items-center gap-3 bg-red-600/80 backdrop-blur-sm rounded-full px-8 py-3 shadow-2xl"
                    style={{ animation: 'pulse 1.5s ease-in-out infinite' }}
                  >
                    <div className="w-4 h-4 rounded-full bg-white" />
                    <span className="text-white text-xl font-extrabold tracking-wider">
                      RECORDING
                    </span>
                  </motion.div>
                </div>
              </>
            )}

            {/* "Shot X of Y" info — sekarang digabung dengan shutter button
                (lihat bottom capture button). Tidak ada teks terpisah lagi. */}

            {/* v4.7.13: Hapus "Ready" text — tidak perlu, preview sudah jelas.
                Sebelumnya muncul dengan latar gelap yang terlihat seperti glitch. */}

            {mode === 'video' ? (
              isRecording ? (
                null
              ) : (
                <button
                  onClick={() => {
                    // v4.7.34: Set hidePalmTrigger SEBELUM countdown — prevent glitch
                    setHidePalmTrigger(true)
                    if (palmTriggerRef.current) {
                      palmTriggerRef.current.dispose?.()
                      palmTriggerRef.current = null
                    }
                    setPalmTriggerActive(false)
                    setPalmState('none')
                    setPhase('countdown')
                    runCountdown()
                  }}
                  className="w-16 h-16 sm:w-20 sm:h-20 md:w-24 md:h-24 rounded-full border-4 transition-transform hover:scale-105 flex items-center justify-center bg-gradient-to-br from-gold-300 to-gold-500 border-white/80 shadow-glow-gold"
                >
                  <Video className="w-7 h-7 sm:w-9 sm:h-9 md:w-10 md:h-10 text-purple-haze-950" />
                </button>
              )
            ) : null}
        </div>
      )}

      {phase === 'countdown' && (
        <div className="absolute inset-0 z-10 flex items-center justify-center pointer-events-none">
            <div className="text-[120px] xs:text-[150px] sm:text-[180px] md:text-[200px] font-extrabold aray-gradient-text" style={{ textShadow: '0 0 60px rgba(123, 97, 168, 0.6)' }}>
              {countdown}
            </div>
        </div>
      )}

      {phase === 'flash' && (
        <div className="absolute inset-0 z-10 flex items-center justify-center pointer-events-none">
          {/* v4.7.28: YAP! dengan animasi zoom — CSS animation, tidak pakai framer-motion */}
          <div
            className="text-5xl xs:text-7xl sm:text-8xl font-extrabold aray-gradient-text"
            style={{
              textShadow: '0 0 80px rgba(212, 175, 55, 0.8)',
              animation: 'yapZoom 0.4s cubic-bezier(0.16, 1, 0.3, 1) forwards'
            }}
          >
            YAP!
          </div>
        </div>
      )}

      {phase === 'result' && (
        <div className="absolute inset-0 z-10 flex flex-col md:flex-row items-center justify-center bg-gradient-to-br from-purple-haze-950 via-surface-base to-purple-haze-900 p-4 sm:p-6 md:p-8 overflow-hidden gap-4 md:gap-8">
          {/* v4.7.96: Responsive result layout — flex-col on mobile, flex-row on md+.
              No scroll needed — everything fits in one screen. */}
          {/* Left: Composite preview */}
          <div className="flex-shrink-0 flex flex-col items-center">
            <div className="text-center mb-3 md:mb-4">
              <h1 className="text-2xl xs:text-3xl sm:text-4xl md:text-3xl lg:text-4xl font-extrabold mb-1 aray-gradient-text">
                LOOK AT YOU!
              </h1>
              <p className="text-silver-300 text-sm sm:text-base md:text-lg italic">Your memories are ready.</p>
            </div>

            {mode === 'photo' && compositing && (
              <div className="flex items-center gap-3 text-silver-300">
                <RefreshCw className="w-5 h-5 animate-spin text-purple-haze-300" />
                <span className="text-sm">Compositing template...</span>
              </div>
            )}
            {mode === 'photo' && compositeUrl && (
              <div className="max-w-[180px] sm:max-w-[240px] md:max-w-[280px] lg:max-w-sm mx-auto">
                <img
                  src={compositeUrl}
                  alt="Template composite"
                  className="max-h-[35vh] sm:max-h-[40vh] md:max-h-[50vh] lg:max-h-[60vh] rounded-xl border-2 border-gold-400/40 shadow-glow-gold mx-auto"
                />
              </div>
            )}
          </div>

          {/* Right: Actions + individual shots */}
          <div className="flex flex-col items-center gap-3 md:gap-4 max-w-full md:max-w-md">
            {/* v4.6.2: Individual photos — KLIK untuk retake */}
            {mode === 'photo' && (
              <div className="grid grid-cols-4 gap-2 sm:gap-3 max-w-full">
                {capturedShots.map((shot) => (
                  <motion.button
                    key={shot.shotNumber}
                    initial={{ scale: 0.8, opacity: 0, y: 20 }}
                    animate={{ scale: 1, opacity: 1, y: 0 }}
                    transition={{ delay: shot.shotNumber * 0.1 }}
                    onClick={() => retakeShot(shot.shotNumber)}
                    className="relative aspect-[3/2] rounded-lg sm:rounded-xl overflow-hidden border-2 border-purple-haze-500/30 hover:border-gold-400/60 shadow-card group cursor-pointer transition-all"
                    title={`Retake shot ${shot.shotNumber}`}
                  >
                    <img src={shot.dataUrl} alt={`Shot ${shot.shotNumber}`} className="w-full h-full object-cover" />
                    <div className="absolute inset-0 bg-black/60 opacity-0 group-hover:opacity-100 transition-opacity flex items-center justify-center">
                      <div className="text-center">
                        <RotateCcw className="w-5 h-5 sm:w-6 sm:h-6 text-gold-400 mx-auto mb-1" />
                        <span className="text-gold-300 text-[10px] sm:text-xs font-medium">Retake</span>
                      </div>
                    </div>
                    <div className="absolute top-1 left-1 bg-black/60 text-white text-[10px] font-bold rounded px-1.5 py-0.5">
                      {shot.shotNumber}
                    </div>
                  </motion.button>
                ))}
              </div>
            )}

            {/* v4.5.11: Hapus "Video saved successfully" — tidak professional */}

            {/* v4.7.101: Responsive button layout — queue number ALWAYS visible.
                Queue number gets its own row so it never gets squeezed out. */}
            <div className="flex flex-col items-center gap-2 w-full">
              {/* Queue number — always full width, always visible */}
              <div className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-purple-haze-500/15 border border-purple-haze-500/30">
                <KeyRound className="w-3.5 h-3.5 text-gold-400 shrink-0" />
                <span className="text-xs sm:text-sm text-silver-200 whitespace-nowrap">
                  Antrean ke: <span className="text-gold-300 font-bold text-sm sm:text-base">{queueNumber}</span>
                </span>
              </div>
              {/* Action buttons — wrap if needed, queue stays on its own row */}
              <div className="flex items-center gap-2 sm:gap-3 flex-wrap justify-center">
              {settings?.show_print_button !== false && (
              <ArayButton
                variant="silver"
                icon={<Printer className="w-4 h-4" />}
                onClick={async () => {
                  const mediaId = compositeMediaId ?? capturedShots[0]?.mediaId ?? ''
                  if (!mediaId) return
                  // v4.3.3: Pass print settings ke IPC
                  const printSettings = {
                    paper_size: settings?.print_paper_size || '4x6',
                    custom_width: settings?.print_custom_width || 100,
                    custom_height: settings?.print_custom_height || 150,
                    copies: settings?.print_copies || 1,
                    color: settings?.print_color !== false,
                    orientation: settings?.print_orientation || 'portrait',
                    quality: settings?.print_quality || 'normal',
                    fit: settings?.print_fit || 'contain'
                  }
                  await window.aray.print.queue(
                    mediaId,
                    settings?.printer_name || undefined,
                    settings?.print_copies || 1,
                    printSettings
                  )
                }}
              >
                Print
              </ArayButton>
              )}
              {settings?.show_share_button !== false && settings?.share_qr_enabled && settings?.share_qr_link && (
                <ArayButton
                  variant="silver"
                  icon={<Share2 className="w-4 h-4" />}
                  onClick={async () => {
                    try {
                      const link = settings.share_qr_link!
                      const dataUrl = await QRCode.toDataURL(link, {
                        width: 400,
                        margin: 2,
                        color: { dark: '#0F0B1A', light: '#FFFFFF' }
                      })
                      setQrDataUrl(dataUrl)
                      setShowQrModal(true)
                    } catch (e) {
                      console.error('[Booth] QR generation failed:', e)
                    }
                  }}
                >
                  Share
                </ArayButton>
              )}
              {settings?.show_print_button !== false && (
                <ArayButton
                  variant="silver"
                  icon={<Printer className="w-4 h-4" />}
                  onClick={async () => {
                    const mediaId = compositeMediaId ?? capturedShots[0]?.mediaId ?? ''
                    if (!mediaId) return
                    const printSettings = {
                      paper_size: settings?.print_paper_size || '4x6',
                      custom_width: settings?.print_custom_width || 100,
                      custom_height: settings?.print_custom_height || 150,
                      copies: settings?.print_copies || 1,
                      color: settings?.print_color !== false,
                      orientation: settings?.print_orientation || 'portrait',
                      quality: settings?.print_quality || 'normal',
                      fit: settings?.print_fit || 'contain'
                    }
                    await window.aray.print.queue(
                      mediaId,
                      settings?.printer_name || undefined,
                      settings?.print_copies || 1,
                      printSettings
                    )
                  }}
                  className="text-xs sm:text-sm"
                >
                  Print
                </ArayButton>
                )}
                {settings?.show_share_button !== false && settings?.share_qr_enabled && (
                <ArayButton
                  variant="silver"
                  icon={<Share2 className="w-4 h-4" />}
                  onClick={async () => {
                    if (!settings?.share_qr_link) return
                    try {
                      const QRCode = (await import('qrcode')).default
                      const dataUrl = await QRCode.toDataURL(settings.share_qr_link, {
                        width: 256,
                        margin: 1,
                        color: { dark: '#0F0B1A', light: '#FFFFFF' }
                      })
                      setQrDataUrl(dataUrl)
                      setShowQrModal(true)
                    } catch (e) {
                      console.error('[Booth] QR generation failed:', e)
                    }
                  }}
                  className="text-xs sm:text-sm"
                >
                  Share
                </ArayButton>
                )}
                <ArayButton
                  variant="ghost"
                  icon={<RotateCcw className="w-4 h-4" />}
                  className="text-xs sm:text-sm"
                  onClick={() => {
                    cleanupAllRecording()
                    setCapturedShots([])
                    setCurrentShot(1)
                    setCompositeUrl(null)
                    setCompositeMediaId(null)
                    setRetakeShotNumber(null)
                    setCountdown(0)
                    setLastFlash(false)
                    setHidePalmTrigger(false)
                    ;(window as any).__aray_current_session_id = undefined
                    if (streamRef.current || uvcActiveRef.current || ptpActiveRef.current) {
                      setPhase('preview')
                    } else {
                      setPhase('greeting')
                    }
                  }}
                >
                  Take Again
                </ArayButton>
                <ArayButton
                  variant="gold"
                  icon={<Sparkles className="w-4 h-4" />}
                  className="text-xs sm:text-sm"
                  onClick={() => {
                    cleanupAllRecording()
                    setCapturedShots([])
                    setCurrentShot(1)
                    setCompositeUrl(null)
                    setCompositeMediaId(null)
                    setRetakeShotNumber(null)
                    setCountdown(0)
                    setLastFlash(false)
                    setError(null)
                    setPalmState('none')
                    setPalmStatus('unloaded')
                    setPalmError(null)
                    setPalmProgress(0)
                    setQrDataUrl(null)
                    setShowQrModal(false)
                    setShowPasswordModal(false)
                    setPasswordInput('')
                    setPasswordError(false)
                    setHidePalmTrigger(false)
                    ;(window as any).__aray_current_session_id = undefined
                    setPhase('greeting')
                  }}
                >
                  Done
                </ArayButton>
              </div>
            </div>
          </div>
        </div>
      )}

        {phase === 'error' && (
          <motion.div
            key="error"
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            className="absolute inset-0 z-10 flex items-center justify-center bg-surface-base p-8"
          >
            <div className="text-center max-w-md">
              <AlertTriangle className="w-16 h-16 text-yellow-400 mx-auto mb-4" />
              <h2 className="text-2xl font-bold mb-2">Oops.</h2>
              <p className="text-silver-300 mb-6">{error ?? 'Something went wrong.'}</p>
              <p className="text-silver-500 text-sm mb-6 italic">
                "Your camera took a little break. Please reconnect it."
              </p>
              <div className="flex items-center justify-center gap-3">
                <ArayButton variant="ghost" onClick={() => navigate('/dashboard')}>
                  Back to Dashboard
                </ArayButton>
                <ArayButton
                  variant="gold"
                  icon={<RefreshCw className="w-4 h-4" />}
                  onClick={async () => {
                    stopCamera()
                    const ok = await startCamera()
                    if (ok) setPhase('preview')
                  }}
                >
                  Retry Camera
                </ArayButton>
              </div>
            </div>
          </motion.div>
        )}
      </AnimatePresence>

      {/* Capture button (visible during preview, PHOTO mode only)
          v4.1.8: SELALU tampil termasuk saat fullscreen booth.
          Shot count "1/2" digabung di dalam lingkaran shutter (compact format). */}
      {phase === 'preview' && mode === 'photo' && (
        <div className="absolute bottom-8 left-1/2 -translate-x-1/2 z-30">
          <button
            onClick={() => {
              // v4.7.34: Set hidePalmTrigger SEBELUM countdown
              setHidePalmTrigger(true)
              if (palmTriggerRef.current) {
                palmTriggerRef.current.dispose?.()
                palmTriggerRef.current = null
              }
              setPalmTriggerActive(false)
              setPalmState('none')
              setPhase('countdown')
              runCountdown()
            }}
            className="relative w-16 h-16 sm:w-20 sm:h-20 md:w-24 md:h-24 rounded-full bg-gradient-to-br from-gold-300 to-gold-500 border-4 border-white/80 shadow-glow-gold hover:scale-105 transition-transform flex flex-col items-center justify-center"
          >
            <Camera className="w-5 h-5 sm:w-6 sm:h-6 md:w-7 md:h-7 text-purple-haze-950" />
            <span className="text-purple-haze-950 text-xs sm:text-sm font-extrabold leading-none mt-1">
              {currentShot}/{totalShots}
            </span>
          </button>
        </div>
      )}

      {/* v4.3.9: Footer — tampil di booth fullscreen mode juga.
          Multi-phrase dengan style berbeda, fit 9:16 vertical. */}
      {fullscreenBooth && (
        <footer className="absolute bottom-0 left-0 right-0 h-10 px-2 flex items-center justify-center gap-1.5 bg-black/40 flex-wrap z-20">
          <span className="text-[10px] text-silver-600">© 2026 ·</span>
          <span className="text-[10px] text-silver-500">Made by</span>
          <span className="text-[10px] text-gold-400 font-semibold">Fajrianor</span>
          <span className="text-[10px] text-silver-600">-</span>
          <span className="text-[10px] text-purple-haze-300 font-medium">ARAY: Are You Ready? and....Yapping!</span>
          <span className="text-[10px] text-silver-600">-</span>
          <span className="text-[10px] text-silver-400">Pusat Humas dan Keterbukaan Informasi</span>
          <span className="text-[10px] text-silver-600">·</span>
          <span className="text-[10px] text-silver-300">UIN Antasari Banjarmasin</span>
        </footer>
      )}
    </div>
  )
}

function sleep(ms: number) {
  return new Promise((r) => setTimeout(r, ms))
}
