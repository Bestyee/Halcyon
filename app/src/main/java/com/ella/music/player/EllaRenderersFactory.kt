package com.ella.music.player

import android.content.Context
import android.os.Handler
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.ffmpeg.FfmpegAudioRenderer
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.AudioTrackAudioOutputProvider
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.DefaultAudioTrackBufferSizeProvider
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import java.util.ArrayList

/**
 * Custom [DefaultRenderersFactory] providing FFmpeg audio fallback (including broken Qualcomm ALAC
 * decoders), ReplayGain/crossfade gain envelope, and standard Android AudioTrack output.
 */
@UnstableApi
class EllaRenderersFactory(context: Context) : DefaultRenderersFactory(context) {

    private var extraAudioProcessors: List<AudioProcessor> = emptyList()
    private var transitionGainAudioProcessor: CrossfadeGainAudioProcessor? = null
    private var playbackOutputSettings: PlaybackOutputSettings = PlaybackOutputSettings()

    fun setExtraAudioProcessors(processors: List<AudioProcessor>) {
        extraAudioProcessors = processors
    }

    /** Each decoder owns its fade envelope and ReplayGain before handing PCM to the sink. */
    internal fun setTransitionGainAudioProcessor(processor: CrossfadeGainAudioProcessor?) {
        transitionGainAudioProcessor = processor
    }

    fun setPlaybackOutputSettings(settings: PlaybackOutputSettings) {
        this.playbackOutputSettings = settings
    }

    override fun buildAudioRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        audioSink: AudioSink,
        eventHandler: Handler,
        eventListener: AudioRendererEventListener,
        out: ArrayList<Renderer>
    ) {
        val safeMediaCodecSelector = MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
            val decoders = mediaCodecSelector.getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnelingDecoder)
            decoders.filterNot { decoder ->
                // c2.qti.alac.sw.decoder on Qualcomm/Xiaomi devices is broken and crashes immediately.
                // Filter out broken system ALAC decoders so ExoPlayer seamlessly falls back to FFmpeg.
                decoder.name.equals("c2.qti.alac.sw.decoder", ignoreCase = true) ||
                    (mimeType.contains("alac", ignoreCase = true) && decoder.name.contains("alac", ignoreCase = true))
            }
        }
        super.buildAudioRenderers(
            context,
            extensionRendererMode,
            safeMediaCodecSelector,
            enableDecoderFallback,
            audioSink,
            eventHandler,
            eventListener,
            out
        )
        val systemIndex = out.indexOfFirst { it is MediaCodecAudioRenderer }
        if (systemIndex >= 0) out[systemIndex] = CapacityAwareAudioRenderer(
            context, getCodecAdapterFactory(), safeMediaCodecSelector, enableDecoderFallback,
            eventHandler, eventListener, audioSink)
        if (extensionRendererMode != EXTENSION_RENDERER_MODE_OFF && out.none { it is FfmpegAudioRenderer }) {
            val renderer = FfmpegAudioRenderer(eventHandler, eventListener, audioSink)
            if (extensionRendererMode == EXTENSION_RENDERER_MODE_PREFER) out.add(0, renderer) else out.add(renderer)
        }
        out.add(0, FfmpegAudioRenderer(eventHandler, eventListener, audioSink, null,
            ::needsCompatibleSoftwareAudioDecoder))
    }

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean
    ): AudioSink? {
        val processors = buildList {
            addAll(extraAudioProcessors)
            if (playbackOutputSettings.needsFormatProcessor) {
                add(OutputFormatAudioProcessor(playbackOutputSettings))
            }
            transitionGainAudioProcessor?.let { add(it) }
            add(OutputProbeAudioProcessor(PlaybackAudioOutputState::updatePcmOutput))
        }
        PlaybackAudioOutputState.updateBackend("AudioTrack")
        return if (processors.isNotEmpty() || playbackOutputSettings.forceFloatOutput) {
            DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(enableFloatOutput || playbackOutputSettings.forceFloatOutput)
                .setEnableAudioOutputPlaybackParameters(enableAudioTrackPlaybackParams)
                .setAudioProcessors(processors.toTypedArray<AudioProcessor>())
                .setAudioOutputProvider(
                    AudioTrackAudioOutputProvider.Builder(context)
                        .setAudioTrackBufferSizeProvider(
                            DefaultAudioTrackBufferSizeProvider.Builder()
                                .setTargetPcmBufferDurationUs(300_000)
                                .build()
                        )
                        .build()
                )
                .build()
        } else {
            super.buildAudioSink(
                context,
                enableFloatOutput,
                enableAudioTrackPlaybackParams
            )
        }
    }
}
