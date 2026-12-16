package com.novahdmi.app

import com.novahdmi.app.model.BufferPreset
import com.novahdmi.app.model.ControlProtocol
import com.novahdmi.app.model.DefaultPresets
import com.novahdmi.app.model.HdmiSource
import com.novahdmi.app.model.SourceCategory
import com.novahdmi.app.model.StreamConfig
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HdmiModelsTest {

    @Test
    fun defaultPresetsCoverAllCoreCategories() {
        val presets = DefaultPresets.initialSources()
        val categories = presets.map { it.category }.toSet()
        assertTrue(categories.contains(SourceCategory.HDMI_GENERIC))
        assertTrue(categories.contains(SourceCategory.PLAYSTATION))
        assertTrue(categories.contains(SourceCategory.XBOX))
        assertTrue(categories.contains(SourceCategory.NINTENDO_SWITCH))
        assertTrue(categories.contains(SourceCategory.SKY_TV))
        assertTrue(categories.contains(SourceCategory.VIRGIN_MEDIA))
        assertTrue(categories.contains(SourceCategory.CABLE_SATELLITE))
        assertTrue(categories.contains(SourceCategory.BLURAY))
        assertTrue(categories.contains(SourceCategory.COMPUTER))
    }

    @Test
    fun streamConfigBufferBoundsAreConsistent() {
        val cfg = StreamConfig(
            enabled = true,
            url = "rtsp://192.168.1.90:554/live",
            bufferPreset = BufferPreset.ULTRA_LOW,
            useCustomBuffer = true,
            customMinBufferMs = 200,
            customMaxBufferMs = 150
        )
        assertEquals(200, cfg.effectiveMinBufferMs())
        assertTrue(cfg.effectiveMaxBufferMs() > cfg.effectiveMinBufferMs())
    }

    @Test
    fun hdmiSourceRoundTripSerializationPreservesFields() {
        val json = Json { encodeDefaults = true }
        val src = DefaultPresets.createPresetForCategory(
            category = SourceCategory.PLAYSTATION,
            portNumber = 2,
            controllerId = "tv_1",
            protocol = ControlProtocol.LG_WEBOS_SSAP
        )
        val encoded = json.encodeToString(src)
        val decoded = json.decodeFromString<HdmiSource>(encoded)
        assertEquals(src, decoded)
    }
}
