package com.fintrack.app.core.update

/**
 * Version rules shared with the release workflow (.github/workflows/release.yml):
 * tag "v1.2.3" → versionName "1.2.3", versionCode 1*10000 + 2*100 + 3 = 10203.
 * Older releases were tagged "Fintrack-v1.1.2", so the version is found anywhere in the tag.
 */
object ReleaseVersion {
    private val VERSION = Regex("""(\d+)\.(\d+)\.(\d+)""")

    fun codeFromTag(tag: String): Int? =
        VERSION.find(tag)?.destructured?.let { (major, minor, patch) ->
            major.toInt() * 10000 + minor.toInt() * 100 + patch.toInt()
        }

    fun nameFromTag(tag: String): String? = VERSION.find(tag)?.value

    /** 10203 → "1.2.3" (Play only reports the version code). */
    fun nameFromCode(code: Int): String = "${code / 10000}.${code / 100 % 100}.${code % 100}"

    /**
     * The APK to download from a release's assets: the "mpesa" APK for the M-Pesa build,
     * otherwise the plain one. Matches both "fintrack-mpesa.apk" and "FinTrack-1.2.0-mpesa.apk".
     */
    fun pickApk(assetNames: List<String>, mpesa: Boolean): String? =
        assetNames
            .filter { it.endsWith(".apk", ignoreCase = true) }
            .firstOrNull { it.contains("mpesa", ignoreCase = true) == mpesa }

    /** Release notes are Markdown; the banner shows a short plain-text version. */
    fun plainNotes(markdown: String?, maxLength: Int = 280): String? {
        val text = markdown
            ?.lines()
            ?.map { it.trim().trimStart('#', '-', '*', ' ').replace("**", "").replace("`", "") }
            ?.filter { it.isNotBlank() }
            ?.joinToString(" · ")
            ?.takeIf { it.isNotBlank() }
            ?: return null
        return if (text.length <= maxLength) text else text.take(maxLength).trimEnd() + "…"
    }
}
