package com.example.domain

data class VideoTemplateDef(
    val id: String,
    val name: String,
    val description: String,
    val duration: Int,
    val motionType: String
)

object ArayVideoTemplates {
    val ALL: List<VideoTemplateDef> = listOf(
        VideoTemplateDef("plain", "Plain (No Effect)", "Raw video tanpa motion effect", 10, "none"),
        // 10s
        VideoTemplateDef("viral-bounce-10", "Viral Bounce 10s", "Bounce zoom + glitch shake + pulse beat. TikTok viral style.", 10, "bounce-glitch-pulse"),
        VideoTemplateDef("speed-ramp-10", "Speed Ramp 10s", "Progressive zoom with accelerating bounce. Reels transition style.", 10, "speed-ramp-freeze"),
        VideoTemplateDef("whip-pan-10", "Whip Pan 10s", "Whip pan + bounce + shake. Music video transition feel.", 10, "whip-bounce-shake"),
        VideoTemplateDef("boomerang-glam-10", "Boomerang Glam 10s", "Smooth boomerang + slow zoom + pulse. IG Stories style.", 10, "boomerang-zoom-pulse"),
        VideoTemplateDef("party-energy-10", "Party Energy 10s", "Fast bounce + glitch + speed burst. EDM concert vibe.", 10, "party-glitch-speed"),
        // 15s
        VideoTemplateDef("dolly-zoom-15", "Dolly Zoom 15s", "Vertigo dolly zoom + shake + pulse. Cinematic thriller.", 15, "dolly-shake-pulse"),
        VideoTemplateDef("cinematic-slow-15", "Cinematic Slow 15s", "Slow push + sway + subtle shake. Documentary aesthetic.", 15, "slow-sway-shake"),
        VideoTemplateDef("orbit-15", "Orbit 15s", "360° orbit feel + zoom + bounce. Music video 360 style.", 15, "orbit-zoom-bounce"),
        VideoTemplateDef("vhs-retro-15", "VHS Retro 15s", "VHS shake + glitch + bounce. 90s analog nostalgia.", 15, "vhs-glitch-bounce"),
        VideoTemplateDef("beat-sync-15", "Beat Sync 15s", "Pulse beat + speed ramp + bounce. Music-synced energy.", 15, "beat-speed-bounce"),
        // 20s
        VideoTemplateDef("epic-zoom-20", "Epic Zoom 20s", "Slow dolly + pulse + freeze end. Movie trailer style.", 20, "epic-dolly-pulse-freeze"),
        VideoTemplateDef("travel-vlog-20", "Travel Vlog 20s", "Sway + slow zoom + bounce. Travel vlog aesthetic.", 20, "travel-sway-zoom-bounce"),
        VideoTemplateDef("concert-mosh-20", "Concert Mosh 20s", "Heavy shake + glitch + speed burst. Live concert mosh pit.", 20, "concert-shake-glitch-speed"),
        VideoTemplateDef("dreamy-loop-20", "Dreamy Loop 20s", "Slow zoom + pulse + boomerang end. Dreamy aesthetic loop.", 20, "dreamy-zoom-pulse-boom"),
        VideoTemplateDef("action-burst-20", "Action Burst 20s", "Speed ramp + shake + freeze. Action movie sequence.", 20, "action-speed-shake-freeze"),
        // 30s
        VideoTemplateDef("cinematic-30", "Cinematic 30s", "Slow dolly + sway + pulse + freeze. Full movie trailer.", 30, "cinematic-dolly-sway-pulse-freeze"),
        VideoTemplateDef("viral-story-30", "Viral Story 30s", "Speed ramp + bounce + glitch + shake. TikTok story style.", 30, "viral-speed-bounce-glitch-shake"),
        VideoTemplateDef("wedding-romance-30", "Wedding Romance 30s", "Slow zoom + sway + pulse + boomerang. Romantic wedding.", 30, "wedding-zoom-sway-pulse-boom"),
        VideoTemplateDef("party-anthem-30", "Party Anthem 30s", "Bounce + beat + glitch + speed. Club party anthem.", 30, "party-bounce-beat-glitch-speed"),
        VideoTemplateDef("retro-vhs-30", "Retro VHS 30s", "VHS shake + glitch + bounce + sway. 90s full nostalgia.", 30, "retro-vhs-glitch-bounce-sway")
    )

    fun findById(id: String): VideoTemplateDef = ALL.firstOrNull { it.id == id } ?: ALL[1]
}
