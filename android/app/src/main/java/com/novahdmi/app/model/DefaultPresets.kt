package com.novahdmi.app.model

object DefaultPresets {

    val accentColorOptions: List<Pair<String, Long>> = listOf(
        "Apple Blue" to 0xFF0A84FF,
        "Cyan Pulse" to 0xFF64D2FF,
        "Emerald" to 0xFF30D158,
        "Crimson" to 0xFFFF453A,
        "Amber Gold" to 0xFFFF9F0A,
        "Violet" to 0xFFBF5AF2,
        "Silver" to 0xFFAEAEB2
    )

    fun initialSources(): List<HdmiSource> = listOf(
        HdmiSource(
            id = "hdmi_1",
            name = "HDMI 1",
            subtitle = "Primary Display Input",
            category = SourceCategory.HDMI_GENERIC,
            icon = SourceIcon.HDMI,
            accentColorHex = 0xFF0A84FF,
            backgroundStyle = BackgroundStyle.ROYAL_BLUE,
            isFavorite = true,
            sortOrder = 0,
            switchConfig = SwitchCommandConfig(
                protocol = ControlProtocol.NONE_STREAM_ONLY,
                hdmiPortNumber = 1,
                externalInputId = "HDMI_1"
            )
        ),
        HdmiSource(
            id = "hdmi_2",
            name = "HDMI 2",
            subtitle = "Secondary Input / eARC",
            category = SourceCategory.HDMI_GENERIC,
            icon = SourceIcon.HDMI,
            accentColorHex = 0xFF30D158,
            backgroundStyle = BackgroundStyle.EMERALD_PULSE,
            isFavorite = true,
            sortOrder = 1,
            switchConfig = SwitchCommandConfig(
                protocol = ControlProtocol.NONE_STREAM_ONLY,
                hdmiPortNumber = 2,
                externalInputId = "HDMI_2"
            )
        ),
        HdmiSource(
            id = "hdmi_3",
            name = "HDMI 3",
            subtitle = "Auxiliary HDMI Port",
            category = SourceCategory.HDMI_GENERIC,
            icon = SourceIcon.HDMI,
            accentColorHex = 0xFFBF5AF2,
            backgroundStyle = BackgroundStyle.VIOLET_NEBULA,
            sortOrder = 2,
            switchConfig = SwitchCommandConfig(
                protocol = ControlProtocol.NONE_STREAM_ONLY,
                hdmiPortNumber = 3,
                externalInputId = "HDMI_3"
            )
        ),
        HdmiSource(
            id = "hdmi_4",
            name = "HDMI 4",
            subtitle = "Studio / Capture Input",
            category = SourceCategory.HDMI_GENERIC,
            icon = SourceIcon.HDMI,
            accentColorHex = 0xFFFF9F0A,
            backgroundStyle = BackgroundStyle.AMBER_CINEMA,
            sortOrder = 3,
            switchConfig = SwitchCommandConfig(
                protocol = ControlProtocol.NONE_STREAM_ONLY,
                hdmiPortNumber = 4,
                externalInputId = "HDMI_4"
            )
        ),
        HdmiSource(
            id = "playstation",
            name = "PlayStation",
            subtitle = "PS5 / PS4 Console",
            category = SourceCategory.PLAYSTATION,
            icon = SourceIcon.PLAYSTATION,
            accentColorHex = 0xFF2979FF,
            backgroundStyle = BackgroundStyle.ROYAL_BLUE,
            sortOrder = 4,
            switchConfig = SwitchCommandConfig(
                protocol = ControlProtocol.NONE_STREAM_ONLY,
                hdmiPortNumber = 1,
                externalInputId = "HDMI_1"
            )
        ),
        HdmiSource(
            id = "xbox",
            name = "Xbox",
            subtitle = "Xbox Series X | S",
            category = SourceCategory.XBOX,
            icon = SourceIcon.XBOX,
            accentColorHex = 0xFF30D158,
            backgroundStyle = BackgroundStyle.EMERALD_PULSE,
            sortOrder = 5,
            switchConfig = SwitchCommandConfig(
                protocol = ControlProtocol.NONE_STREAM_ONLY,
                hdmiPortNumber = 2,
                externalInputId = "HDMI_2"
            )
        ),
        HdmiSource(
            id = "nintendo_switch",
            name = "Nintendo Switch",
            subtitle = "Docked Console",
            category = SourceCategory.NINTENDO_SWITCH,
            icon = SourceIcon.SWITCH,
            accentColorHex = 0xFFFF453A,
            backgroundStyle = BackgroundStyle.CRIMSON_GLOW,
            sortOrder = 6,
            switchConfig = SwitchCommandConfig(
                protocol = ControlProtocol.NONE_STREAM_ONLY,
                hdmiPortNumber = 3,
                externalInputId = "HDMI_3"
            )
        ),
        HdmiSource(
            id = "sky_tv",
            name = "Sky TV",
            subtitle = "Sky Q / Sky Stream Box",
            category = SourceCategory.SKY_TV,
            icon = SourceIcon.SKY,
            accentColorHex = 0xFF64D2FF,
            backgroundStyle = BackgroundStyle.TEAL_STUDIO,
            sortOrder = 7,
            switchConfig = SwitchCommandConfig(
                protocol = ControlProtocol.NONE_STREAM_ONLY,
                hdmiPortNumber = 2,
                externalInputId = "HDMI_2"
            )
        ),
        HdmiSource(
            id = "virgin_media",
            name = "Virgin Media",
            subtitle = "TV 360 / V6 Box",
            category = SourceCategory.VIRGIN_MEDIA,
            icon = SourceIcon.VIRGIN,
            accentColorHex = 0xFFFF375F,
            backgroundStyle = BackgroundStyle.CRIMSON_GLOW,
            sortOrder = 8,
            switchConfig = SwitchCommandConfig(
                protocol = ControlProtocol.NONE_STREAM_ONLY,
                hdmiPortNumber = 3,
                externalInputId = "HDMI_3"
            )
        ),
        HdmiSource(
            id = "cable_satellite",
            name = "Cable & Satellite",
            subtitle = "Set-Top Receiver",
            category = SourceCategory.CABLE_SATELLITE,
            icon = SourceIcon.SATELLITE,
            accentColorHex = 0xFF5E5CE6,
            backgroundStyle = BackgroundStyle.OBSIDIAN_GLASS,
            sortOrder = 9,
            switchConfig = SwitchCommandConfig(
                protocol = ControlProtocol.NONE_STREAM_ONLY,
                hdmiPortNumber = 4,
                externalInputId = "HDMI_4"
            )
        ),
        HdmiSource(
            id = "bluray",
            name = "Blu-ray Player",
            subtitle = "4K UHD Disc Deck",
            category = SourceCategory.BLURAY,
            icon = SourceIcon.BLURAY,
            accentColorHex = 0xFF0A84FF,
            backgroundStyle = BackgroundStyle.OBSIDIAN_GLASS,
            sortOrder = 10,
            switchConfig = SwitchCommandConfig(
                protocol = ControlProtocol.NONE_STREAM_ONLY,
                hdmiPortNumber = 4,
                externalInputId = "HDMI_4"
            )
        ),
        HdmiSource(
            id = "computer",
            name = "Computer",
            subtitle = "Desktop / HTPC / Mac",
            category = SourceCategory.COMPUTER,
            icon = SourceIcon.PC,
            accentColorHex = 0xFF64D2FF,
            backgroundStyle = BackgroundStyle.TEAL_STUDIO,
            sortOrder = 11,
            switchConfig = SwitchCommandConfig(
                protocol = ControlProtocol.NONE_STREAM_ONLY,
                hdmiPortNumber = 4,
                externalInputId = "HDMI_4"
            )
        )
    )

    fun createPresetForCategory(
        category: SourceCategory,
        portNumber: Int,
        controllerId: String = "",
        protocol: ControlProtocol = ControlProtocol.NONE_STREAM_ONLY
    ): HdmiSource {
        val id = "${category.name.lowercase()}_${System.currentTimeMillis() % 100000}"
        return when (category) {
            SourceCategory.PLAYSTATION -> HdmiSource(
                id = id, name = "PlayStation", subtitle = "HDMI $portNumber",
                category = category, icon = SourceIcon.PLAYSTATION,
                accentColorHex = 0xFF2979FF, backgroundStyle = BackgroundStyle.ROYAL_BLUE,
                switchConfig = SwitchCommandConfig(protocol = protocol, controllerId = controllerId, hdmiPortNumber = portNumber, externalInputId = "HDMI_$portNumber")
            )
            SourceCategory.XBOX -> HdmiSource(
                id = id, name = "Xbox", subtitle = "HDMI $portNumber",
                category = category, icon = SourceIcon.XBOX,
                accentColorHex = 0xFF30D158, backgroundStyle = BackgroundStyle.EMERALD_PULSE,
                switchConfig = SwitchCommandConfig(protocol = protocol, controllerId = controllerId, hdmiPortNumber = portNumber, externalInputId = "HDMI_$portNumber")
            )
            SourceCategory.NINTENDO_SWITCH -> HdmiSource(
                id = id, name = "Nintendo Switch", subtitle = "HDMI $portNumber",
                category = category, icon = SourceIcon.SWITCH,
                accentColorHex = 0xFFFF453A, backgroundStyle = BackgroundStyle.CRIMSON_GLOW,
                switchConfig = SwitchCommandConfig(protocol = protocol, controllerId = controllerId, hdmiPortNumber = portNumber, externalInputId = "HDMI_$portNumber")
            )
            SourceCategory.SKY_TV -> HdmiSource(
                id = id, name = "Sky TV", subtitle = "HDMI $portNumber",
                category = category, icon = SourceIcon.SKY,
                accentColorHex = 0xFF64D2FF, backgroundStyle = BackgroundStyle.TEAL_STUDIO,
                switchConfig = SwitchCommandConfig(protocol = protocol, controllerId = controllerId, hdmiPortNumber = portNumber, externalInputId = "HDMI_$portNumber")
            )
            SourceCategory.VIRGIN_MEDIA -> HdmiSource(
                id = id, name = "Virgin Media", subtitle = "HDMI $portNumber",
                category = category, icon = SourceIcon.VIRGIN,
                accentColorHex = 0xFFFF375F, backgroundStyle = BackgroundStyle.CRIMSON_GLOW,
                switchConfig = SwitchCommandConfig(protocol = protocol, controllerId = controllerId, hdmiPortNumber = portNumber, externalInputId = "HDMI_$portNumber")
            )
            SourceCategory.CABLE_SATELLITE -> HdmiSource(
                id = id, name = "Cable / Satellite", subtitle = "HDMI $portNumber",
                category = category, icon = SourceIcon.SATELLITE,
                accentColorHex = 0xFF5E5CE6, backgroundStyle = BackgroundStyle.OBSIDIAN_GLASS,
                switchConfig = SwitchCommandConfig(protocol = protocol, controllerId = controllerId, hdmiPortNumber = portNumber, externalInputId = "HDMI_$portNumber")
            )
            SourceCategory.BLURAY -> HdmiSource(
                id = id, name = "Blu-ray Player", subtitle = "HDMI $portNumber",
                category = category, icon = SourceIcon.BLURAY,
                accentColorHex = 0xFF0A84FF, backgroundStyle = BackgroundStyle.OBSIDIAN_GLASS,
                switchConfig = SwitchCommandConfig(protocol = protocol, controllerId = controllerId, hdmiPortNumber = portNumber, externalInputId = "HDMI_$portNumber")
            )
            SourceCategory.COMPUTER -> HdmiSource(
                id = id, name = "Computer", subtitle = "HDMI $portNumber",
                category = category, icon = SourceIcon.PC,
                accentColorHex = 0xFF64D2FF, backgroundStyle = BackgroundStyle.TEAL_STUDIO,
                switchConfig = SwitchCommandConfig(protocol = protocol, controllerId = controllerId, hdmiPortNumber = portNumber, externalInputId = "HDMI_$portNumber")
            )
            SourceCategory.CUSTOM -> HdmiSource(
                id = id, name = "Custom Device", subtitle = "HDMI $portNumber",
                category = category, icon = SourceIcon.CUSTOM,
                accentColorHex = 0xFFBF5AF2, backgroundStyle = BackgroundStyle.VIOLET_NEBULA,
                switchConfig = SwitchCommandConfig(protocol = protocol, controllerId = controllerId, hdmiPortNumber = portNumber, externalInputId = "HDMI_$portNumber")
            )
            SourceCategory.HDMI_GENERIC -> HdmiSource(
                id = id, name = "HDMI $portNumber", subtitle = "External Input",
                category = category, icon = SourceIcon.HDMI,
                accentColorHex = 0xFF0A84FF, backgroundStyle = BackgroundStyle.OBSIDIAN_GLASS,
                switchConfig = SwitchCommandConfig(protocol = protocol, controllerId = controllerId, hdmiPortNumber = portNumber, externalInputId = "HDMI_$portNumber")
            )
        }
    }
}
