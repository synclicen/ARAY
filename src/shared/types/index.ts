/**
 * ARAY — Shared Domain Types
 * Dipakai oleh main process, preload, dan renderer.
 */

export type MediaType = 'photo' | 'gif' | 'boomerang' | 'video' | 'video_guestbook' | 'print'

export type SyncStatus =
  | 'LOCAL_ONLY'
  | 'PENDING'
  | 'UPLOADING'
  | 'SYNCED'
  | 'FAILED'
  | 'RETRYING'
  | 'OFFLINE'

export type EventStatus = 'draft' | 'active' | 'archived' | 'deleted'

export interface ArayEvent {
  id: string
  code: string
  name: string
  client: string | null
  venue: string | null
  event_date: string | null
  operator: string | null
  template_id: string | null
  storage_path: string
  google_drive_folder_id: string | null
  sync_status: SyncStatus
  status: EventStatus
  created_at: string
  updated_at: string
}

export interface AraySession {
  id: string
  event_id: string
  type: MediaType
  shot_count: number
  created_at: string
}

export interface ArayMedia {
  id: string
  event_id: string
  session_id: string
  type: MediaType
  original_path: string
  processed_path: string | null
  thumbnail_path: string | null
  checksum: string | null
  sync_status: SyncStatus
  remote_file_id: string | null
  last_error: string | null
  created_at: string
  uploaded_at: string | null
}

export interface ArayTemplate {
  id: string
  name: string
  width: number
  height: number
  layout: any
  is_default: boolean
  created_at: string
  updated_at: string
}

export interface ArayPrintJob {
  id: string
  media_id: string
  printer_name: string
  paper_size: string
  copies: number
  status: 'queued' | 'printing' | 'printed' | 'failed'
  created_at: string
  completed_at: string | null
  error: string | null
}

export interface AraySettings {
  storage_path: string
  first_run_completed: boolean
  kiosk_mode: boolean
  auto_print: boolean
  auto_sync: boolean
  sync_interval: 'immediately' | '30s' | '1m' | '5m' | 'event_end' | 'manual'
  delete_local_after_sync: boolean
  google_drive_connected: boolean
  google_drive_email: string | null
  camera_device_id: string | null
  printer_name: string | null
  booth_countdown_seconds: number
  booth_shot_count: number
  selected_template_id: string
  booth_mode: 'photo' | 'video' | 'combined'
  backup_folder: string | null
  auto_backup: boolean
  camera_effect: string       // photo camera effect
  camera_effect_video: string // video camera effect (separate)
  aspect_ratio: string        // photo aspect ratio
  aspect_ratio_video: string  // video aspect ratio (separate)
  video_template: string
  palm_trigger: boolean
  palm_trigger_sensitivity: number
  /**
   * v4.7.66: Photo fit mode for templates.
   * 'fit'  = contain (full photo visible, black bars if ratio differs) — DEFAULT
   * 'fill' = cover (zoom-crop to fill slot, no black bars)
   * User can toggle in Templates page.
   */
  photo_fit_mode?: 'fit' | 'fill'
  /**
   * v4.7.71: Hardware shutter detection for DSLR via USB capture card.
   * When true, app monitors UVC video feed for "blackout" pattern
   * (DSLR mirror flip causes brief darkening of live view).
   * On detection → triggers capture (same as pressing shutter button in app).
   * Only works with UVC cameras (USB capture card).
   */
  hardware_shutter?: boolean
  /**
   * v4.7.77: Hardware shutter sensitivity.
   * 'auto'   = smart detection for beginners (default) — works with AF, auto exposure
   * 'low'    = only detect long blackouts (stable, may miss quick presses)
   * 'medium' = balanced
   * 'high'   = detect very brief blackouts (responsive, slight false-positive risk)
   */
  hardware_shutter_sensitivity?: 'auto' | 'low' | 'medium' | 'high'
  /**
   * v4.7.79: Disable countdown for hardware shutter.
   * When true + hardware_shutter enabled: pressing DSLR shutter → instant capture
   * (no 3-2-1 countdown). User sees result immediately.
   * Default: false (countdown enabled for consistency).
   */
  hardware_shutter_no_countdown?: boolean
  /**
   * Password untuk exit fullscreen booth mode.
   * Jika kosong, exit fullscreen tanpa password.
   * Default: 'aray' (user bisa ubah di Settings).
   */
  booth_fullscreen_password?: string
  /**
   * Enable Share button di result screen.
   * Jika true, tombol Share muncul setelah booth selesai.
   * Klik -> popup QR code dari share_qr_link.
   */
  share_qr_enabled?: boolean
  /**
   * URL/link yang akan di-encode ke QR code saat user klik Share.
   * Mis. Google Drive folder, website gallery, dll.
   */
  share_qr_link?: string
  /**
   * Show Print button di result screen. Default true.
   */
  show_print_button?: boolean
  /**
   * Show Share button di result screen. Default true.
   * (Jika share_qr_enabled false, Share tetap hidden regardless)
   */
  show_share_button?: boolean
  /**
   * Print settings — dipakai saat print dari booth result.
   */
  print_paper_size?: '4x6' | '5x7' | 'A4' | 'Letter' | 'A6' | 'custom'
  print_custom_width?: number   // mm, for custom paper size
  print_custom_height?: number  // mm, for custom paper size
  print_copies?: number
  print_color?: boolean  // true = color, false = grayscale
  print_orientation?: 'portrait' | 'landscape'
  print_quality?: 'draft' | 'normal' | 'high'
  print_fit?: 'contain' | 'cover'  // how image fits paper
  /**
   * v4.8.0: Camera source — selects which pipeline Booth uses for capture.
   * - 'builtin'         = built-in webcam / getUserMedia (default — original behavior)
   * - 'uvc_capture_card'= USB capture card via UVCCameraNative plugin (HDMI→USB capture)
   * - 'ptp_dslr'        = Direct USB DSLR via PTP protocol (USB cable to camera, no capture card)
   *
   * BACKWARD COMPAT: defaults to 'builtin' so existing settings/users are unaffected.
   * Existing camera_device_id + camera_facing logic still drives 'builtin' + 'uvc_capture_card'.
   * When 'ptp_dslr' is selected, camera_device_id holds the PTP device id (USB vendor/product).
   */
  camera_source?: 'builtin' | 'uvc_capture_card' | 'ptp_dslr'
  /**
   * Camera facing preference.
   * 'user' = front camera (default, selfie-style)
   * 'environment' = back camera
   * Used by Booth's getUserMedia() facingMode constraint.
   */
  camera_facing?: 'user' | 'environment'
  /**
   * Mirror camera preview horizontally.
   * Default: true (front camera looks natural like a mirror).
   * For back camera, user typically wants false (no mirror).
   * Note: this only mirrors the LIVE preview + captured frames if true.
   */
  camera_mirror?: boolean
  /**
   * Photo quality / resolution preset.
   * - 'small':  640×480 max,  JPEG quality 0.7, ~80KB/foto, ~320KB/composite 4-shot
   * - 'medium': 1280×720 max, JPEG quality 0.82, ~250KB/foto, ~1MB/composite
   * - 'high':   1920×1080 max, JPEG quality 0.92, ~500KB/foto, ~2MB/composite
   * - 'original': native canvas res, JPEG quality 0.95, ~1MB/foto, ~4MB/composite
   * Default: 'high' (good balance untuk print 4R/5R + storage hemat)
   */
  photo_quality?: 'small' | 'medium' | 'high' | 'original'
}

export interface StorageInfo {
  path: string
  total_bytes: number
  used_bytes: number
  free_bytes: number
  used_percent: number
  warning: boolean
  critical: boolean
}

export interface CameraDevice {
  id: string
  name: string
  is_connected: boolean
  capabilities: string[]
}

export interface SyncQueueSummary {
  total: number
  synced: number
  pending: number
  failed: number
  uploading: number
}

export interface ArayIPCError {
  code: string
  message: string
  details?: unknown
}

export type ArayIPCResult<T> = { success: true; data: T } | { success: false; error: ArayIPCError }

export interface CreateEventInput {
  name: string
  client?: string
  venue?: string
  event_date?: string
  operator?: string
  template_id?: string
}

export interface UpdateEventInput extends Partial<CreateEventInput> {
  id: string
  status?: EventStatus
}

export interface CaptureResult {
  media_id: string
  original_path: string
  thumbnail_path: string
}
