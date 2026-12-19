package com.hippo.ehviewer.updater

enum class UpdateMirrorOption(
    val id: String,
    val label: String,
    val defaultPrefix: String,
) {
    GHFAST("ghfast", "GHFast", "https://ghfast.top/"),
    GH_PROXY("gh_proxy", "GH-Proxy", "https://gh-proxy.com/"),
    GHPROXY_NET("ghproxy_net", "GHProxy-Net", "https://mirror.ghproxy.com/"),
    CUSTOM("custom", "自定义源", ""),
    ;

    companion object {
        fun fromId(id: String?): UpdateMirrorOption =
            entries.firstOrNull { it.id == id } ?: GHFAST
    }
}

data class UpdateMirrorConfig(
    val useMirror: Boolean = true,
    val selectedMirror: UpdateMirrorOption = UpdateMirrorOption.GHFAST,
    val customMirrorPrefix: String = "",
) {
    fun effectiveMirrorPrefix(): String {
        val raw = when (selectedMirror) {
            UpdateMirrorOption.CUSTOM -> customMirrorPrefix
            else -> selectedMirror.defaultPrefix
        }
        return normalizeMirrorPrefix(raw)
    }

    fun activeMirrorDisplayName(): String {
        if (!useMirror) return "直连 GitHub"
        return when (selectedMirror) {
            UpdateMirrorOption.CUSTOM -> {
                val prefix = effectiveMirrorPrefix()
                if (prefix.isBlank()) "自定义源（未配置）" else "自定义源 ($prefix)"
            }
            else -> selectedMirror.label
        }
    }
}

fun normalizeMirrorPrefix(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return ""
    val withScheme = if (
        trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
    ) {
        trimmed
    } else {
        "https://$trimmed"
    }
    return if (withScheme.endsWith("/")) withScheme else "$withScheme/"
}
