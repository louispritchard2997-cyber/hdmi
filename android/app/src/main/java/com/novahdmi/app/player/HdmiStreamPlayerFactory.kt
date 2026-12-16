package com.novahdmi.app.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.UdpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import com.novahdmi.app.model.ResolutionCap
import com.novahdmi.app.model.StreamConfig
import com.novahdmi.app.model.StreamProtocol

@OptIn(UnstableApi::class)
object HdmiStreamPlayerFactory {

    data class PlayerBundle(
        val player: ExoPlayer,
        val trackSelector: DefaultTrackSelector,
        val audioDelayProcessor: AudioSyncDelayProcessor
    )

    fun createPlayer(
        context: Context,
        config: StreamConfig,
        isPreview: Boolean = false
    ): PlayerBundle {
        val audioDelayProcessor = AudioSyncDelayProcessor(
            initialDelayMs = config.audioSyncDelayMs.coerceAtLeast(0)
        )

        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                ctx: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(ctx)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(audioDelayProcessor))
                    .build()
            }
        }.apply {
            setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)
            setEnableDecoderFallback(true)
            if (config.hardwareDecodePreferred) {
                setMediaCodecSelector(MediaCodecSelector.DEFAULT)
            }
        }

        val trackSelector = DefaultTrackSelector(context).apply {
            applyResolutionCap(this, if (isPreview) ResolutionCap.HD_720 else config.resolutionCap)
        }

        val minBuf = if (isPreview) 250 else config.effectiveMinBufferMs()
        val maxBuf = if (isPreview) 800 else config.effectiveMaxBufferMs()
        val playbackBuf = if (isPreview) 150 else config.effectivePlaybackMs()
        val rebufferBuf = if (isPreview) 250 else config.effectiveRebufferMs()

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(minBuf, maxBuf, playbackBuf, rebufferBuf)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val player = ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .build()
            .apply {
                videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
                if (isPreview) {
                    volume = 0f
                }
            }

        return PlayerBundle(player, trackSelector, audioDelayProcessor)
    }

    fun applyResolutionCap(trackSelector: DefaultTrackSelector, cap: ResolutionCap) {
        val builder = trackSelector.buildUponParameters()
        if (cap == ResolutionCap.NATIVE) {
            builder.clearVideoSizeConstraints()
        } else {
            builder.setMaxVideoSize(cap.maxWidth, cap.maxHeight)
        }
        trackSelector.setParameters(builder)
    }

    fun buildMediaSource(context: Context, config: StreamConfig): MediaSource {
        val uri = Uri.parse(config.url.trim())
        val scheme = uri.scheme?.lowercase().orEmpty()
        val pathLower = uri.toString().lowercase()

        val detectedProtocol = when (config.protocol) {
            StreamProtocol.AUTO -> when {
                scheme == "rtsp" || scheme == "rtsps" -> StreamProtocol.RTSP
                pathLower.contains(".m3u8") -> StreamProtocol.HLS
                scheme == "udp" || scheme == "rtp" -> StreamProtocol.UDP
                else -> StreamProtocol.HTTP_VIDEO
            }
            else -> config.protocol
        }

        val liveConfig = MediaItem.LiveConfiguration.Builder()
            .setTargetOffsetMs(config.effectiveMinBufferMs().toLong().coerceAtLeast(150L))
            .setMinPlaybackSpeed(0.97f)
            .setMaxPlaybackSpeed(1.04f)
            .build()

        val mediaItem = MediaItem.Builder()
            .setUri(uri)
            .setLiveConfiguration(liveConfig)
            .build()

        return when (detectedProtocol) {
            StreamProtocol.RTSP -> {
                RtspMediaSource.Factory()
                    .setForceUseRtpTcp(config.rtspForceTcp)
                    .setTimeoutMs(6000L)
                    .createMediaSource(mediaItem)
            }
            StreamProtocol.HLS -> {
                HlsMediaSource.Factory(DefaultDataSource.Factory(context))
                    .setAllowChunklessPreparation(true)
                    .createMediaSource(mediaItem)
            }
            StreamProtocol.UDP -> {
                val udpFactory = DataSource.Factory {
                    UdpDataSource(UdpDataSource.DEFAULT_MAX_PACKET_SIZE, 8000)
                }
                val tsExtractors = DefaultExtractorsFactory()
                    .setTsExtractorFlags(DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES)
                ProgressiveMediaSource.Factory(udpFactory, tsExtractors)
                    .createMediaSource(mediaItem)
            }
            StreamProtocol.HTTP_TS -> {
                val tsExtractors = DefaultExtractorsFactory()
                    .setTsExtractorFlags(DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES)
                ProgressiveMediaSource.Factory(DefaultDataSource.Factory(context), tsExtractors)
                    .createMediaSource(mediaItem)
            }
            StreamProtocol.HTTP_VIDEO, StreamProtocol.AUTO -> {
                DefaultMediaSourceFactory(context).createMediaSource(mediaItem)
            }
        }
    }

    fun formatPlaybackError(error: PlaybackException): String {
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_DRM_LICENSE_ACQUISITION_FAILED,
            PlaybackException.ERROR_CODE_DRM_PROVISIONING_FAILED,
            PlaybackException.ERROR_CODE_DRM_SCHEME_UNSUPPORTED,
            PlaybackException.ERROR_CODE_DRM_CONTENT_ERROR ->
                "Protected / HDCP content cannot be played. Nova HDMI never bypasses HDCP or DRM."
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                "Could not reach stream encoder. Check IP/port and ensure encoder is streaming."
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED ->
                "Hardware video decoder failed (${error.localizedMessage ?: "unsupported profile"}). Try lowering resolution cap."
            else -> error.localizedMessage ?: "Playback error (${error.errorCodeName})"
        }
    }
}
