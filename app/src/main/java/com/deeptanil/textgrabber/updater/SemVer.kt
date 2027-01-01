package com.deeptanil.textgrabber.updater

data class SemVer(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val prerelease: String? = null
) : Comparable<SemVer> {

    override fun compareTo(other: SemVer): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        if (patch != other.patch) return patch.compareTo(other.patch)

        if (prerelease == null && other.prerelease == null) return 0
        if (prerelease == null) return 1
        if (other.prerelease == null) return -1

        val aParts = prerelease.split('.')
        val bParts = other.prerelease.split('.')
        val maxLen = maxOf(aParts.size, bParts.size)
        for (i in 0 until maxLen) {
            if (i >= aParts.size) return -1
            if (i >= bParts.size) return 1
            val aPart = aParts[i]
            val bPart = bParts[i]
            val aInt = aPart.toIntOrNull()
            val bInt = bPart.toIntOrNull()
            val cmp = when {
                aInt != null && bInt != null -> aInt.compareTo(bInt)
                aInt != null -> -1
                bInt != null -> 1
                else -> aPart.compareTo(bPart)
            }
            if (cmp != 0) return cmp
        }
        return 0
    }

    override fun toString(): String = buildString {
        append("$major.$minor.$patch")
        if (!prerelease.isNullOrBlank()) {
            append("-$prerelease")
        }
    }

    companion object {
        private val REGEX = Regex("""^v?(\d+)\.(\d+)\.(\d+)(?:-([0-9A-Za-z.-]+))?$""")

        fun parseOrNull(raw: String): SemVer? {
            val match = REGEX.matchEntire(raw.trim()) ?: return null
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].toIntOrNull() ?: return null
            val patch = match.groupValues[3].toIntOrNull() ?: return null
            val pre = match.groupValues[4].takeIf { it.isNotEmpty() }
            return SemVer(major, minor, patch, pre)
        }
    }
}
