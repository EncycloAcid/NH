package com.nh.hoopscoach

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontFamily
import java.io.File

/** Paths and version strings that differ per platform. */
object PlatformContext {
    lateinit var filesDir: File
    var versionName: String = "3.9-pro.291"

    val saveFile: File get() = File(filesDir, "dynasty.sav")
}

expect fun hoopsDisplayFont(): FontFamily
expect fun hoopsBodyFont(): FontFamily

expect fun decodeImageBitmap(bytes: ByteArray): ImageBitmap

/** Raw bytes for any asset path under `src/main/assets`, or null if missing. */
expect fun assetBytes(path: String): ByteArray?

/** Raw logo bytes for a school abbreviation, or null if missing. */
fun logoBytes(abbr: String): ByteArray? = assetBytes("logos/${abbr.lowercase()}.webp")

/** Decode a PNG/WebP/JPEG into an ARGB pixel buffer for sprite work. */
expect fun decodeArgbBitmap(bytes: ByteArray): ArgbBitmap?

/** Build a Compose ImageBitmap from ARGB pixels. */
expect fun imageBitmapFromArgb(pixels: IntArray, width: Int, height: Int): ImageBitmap

/**
 * Decode [bytes], center-crop to a square, scale to at most [maxSide], and return JPEG bytes.
 * Used for profile photos. Returns null on failure.
 */
expect fun squareJpegThumbnail(bytes: ByteArray, maxSide: Int = 512): ByteArray?

/** System back / Escape handling. No-op where the platform has no back gesture. */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

/**
 * Opens a "save file" dialog, then writes bytes from [getBytes] to the chosen location.
 * Returns a launcher; call it when the user taps Back up.
 */
@Composable
expect fun rememberSaveExporter(
    suggestedName: String,
    getBytes: suspend () -> ByteArray?,
    onResult: (ok: Boolean) -> Unit,
    mime: String = "application/octet-stream",
): () -> Unit

/** A picture as PNG bytes (for the shareable season card). */
expect fun encodePng(image: androidx.compose.ui.graphics.ImageBitmap): ByteArray?

/**
 * Opens an "open file" dialog and returns the file bytes, or null if cancelled.
 * Returns a launcher; call it when the user taps Restore.
 */
@Composable
expect fun rememberSaveImporter(
    onResult: (bytes: ByteArray?) -> Unit,
): () -> Unit

/**
 * Opens a photo picker and returns image bytes, or null if cancelled / unsupported.
 * Desktop stubs this (photos are Android-only).
 */
@Composable
expect fun rememberProfilePhotoPicker(
    onResult: (bytes: ByteArray?) -> Unit,
): () -> Unit

/** Live-game sounds: the crowd at [level] 0-1 (0 stops it) and the final horn. Failures are silent. */
expect object GameSounds {
    fun crowd(level: Float)
    fun buzzer()
    /** A one-shot from [SoundSynth.sound] ("swish", "whistle", "chant", "roar"); a repeat restarts it. */
    fun play(name: String, volume: Float)
}

/** The Android home-screen widget's lines (a no-op on PC). */
expect fun updateHomeWidget(title: String, line1: String, line2: String)

/** True on PC (Windows / macOS / Linux); false on Android. */
expect val isDesktop: Boolean

/** A subtle vertical scrollbar on PC; no-op on Android where touch scrolling hides scrollbars. */
@Composable
expect fun PlatformVerticalScrollbar(
    scrollState: androidx.compose.foundation.ScrollState,
    modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier,
)

/** A subtle vertical scrollbar for LazyColumns on PC; no-op on Android. */
@Composable
expect fun PlatformLazyVerticalScrollbar(
    listState: androidx.compose.foundation.lazy.LazyListState,
    modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier,
)

/** Best-effort launch of local Ollama on PC (returns true if a process was started). */
expect fun tryStartLocalOllama(): Boolean
