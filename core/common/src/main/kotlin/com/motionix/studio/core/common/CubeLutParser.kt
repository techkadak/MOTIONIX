package com.motionix.studio.core.common

import java.io.BufferedReader
import java.io.Reader

data class CubeLutData(
    val title: String,
    val dimension: Int,
    val is3D: Boolean,
    val domainMin: FloatArray,
    val domainMax: FloatArray,
    val rgbData: FloatArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CubeLutData) return false
        return title == other.title &&
            dimension == other.dimension &&
            is3D == other.is3D &&
            domainMin.contentEquals(other.domainMin) &&
            domainMax.contentEquals(other.domainMax) &&
            rgbData.contentEquals(other.rgbData)
    }

    override fun hashCode(): Int {
        var result = title.hashCode()
        result = 31 * result + dimension
        result = 31 * result + is3D.hashCode()
        result = 31 * result + domainMin.contentHashCode()
        result = 31 * result + domainMax.contentHashCode()
        result = 31 * result + rgbData.contentHashCode()
        return result
    }
}

object CubeLutParser {
    const val MIN_3D_SIZE = 2
    const val MAX_3D_SIZE = 65
    const val MAX_1D_SIZE = 4096
    private const val MAX_LINES = 300_000

    fun parse(reader: Reader, fallbackTitle: String = "Custom LUT"): AppResult<CubeLutData> {
        return try {
            val buffered = BufferedReader(reader)
            var title = fallbackTitle
            var size3d: Int? = null
            var size1d: Int? = null
            val domainMin = floatArrayOf(0f, 0f, 0f)
            val domainMax = floatArrayOf(1f, 1f, 1f)
            val floats = ArrayList<Float>(1024)
            var lineCount = 0

            while (true) {
                val rawLine = buffered.readLine() ?: break
                lineCount++
                if (lineCount > MAX_LINES) {
                    return AppResult.Error(AppError.Security("LUT exceeds maximum line limit ($MAX_LINES)"))
                }
                val line = rawLine.trim()
                if (line.isEmpty() || line.startsWith("#")) continue

                when {
                    line.startsWith("TITLE", ignoreCase = true) -> {
                        val parsed = line.substringAfter("TITLE", "").trim().trim('"')
                        if (parsed.isNotBlank()) title = parsed
                    }
                    line.startsWith("LUT_3D_SIZE", ignoreCase = true) -> {
                        val n = line.split(Regex("\\s+")).getOrNull(1)?.toIntOrNull()
                            ?: return AppResult.Error(AppError.Validation("Invalid LUT_3D_SIZE"))
                        if (n !in MIN_3D_SIZE..MAX_3D_SIZE) {
                            return AppResult.Error(AppError.Validation("Unsupported LUT_3D_SIZE: $n (allowed $MIN_3D_SIZE..$MAX_3D_SIZE)"))
                        }
                        size3d = n
                    }
                    line.startsWith("LUT_1D_SIZE", ignoreCase = true) -> {
                        val n = line.split(Regex("\\s+")).getOrNull(1)?.toIntOrNull()
                            ?: return AppResult.Error(AppError.Validation("Invalid LUT_1D_SIZE"))
                        if (n !in 2..MAX_1D_SIZE) {
                            return AppResult.Error(AppError.Validation("Unsupported LUT_1D_SIZE: $n"))
                        }
                        size1d = n
                    }
                    line.startsWith("DOMAIN_MIN", ignoreCase = true) -> {
                        val parts = line.split(Regex("\\s+"))
                        if (parts.size < 4) return AppResult.Error(AppError.Validation("Invalid DOMAIN_MIN"))
                        for (i in 0..2) {
                            val v = parts[i + 1].toFloatOrNull()
                            if (v == null || !v.isFinite()) return AppResult.Error(AppError.Validation("Non-finite DOMAIN_MIN"))
                            domainMin[i] = v
                        }
                    }
                    line.startsWith("DOMAIN_MAX", ignoreCase = true) -> {
                        val parts = line.split(Regex("\\s+"))
                        if (parts.size < 4) return AppResult.Error(AppError.Validation("Invalid DOMAIN_MAX"))
                        for (i in 0..2) {
                            val v = parts[i + 1].toFloatOrNull()
                            if (v == null || !v.isFinite()) return AppResult.Error(AppError.Validation("Non-finite DOMAIN_MAX"))
                            domainMax[i] = v
                        }
                    }
                    line.startsWith("LUT_1D_INPUT_RANGE", ignoreCase = true) ||
                    line.startsWith("LUT_3D_INPUT_RANGE", ignoreCase = true) -> Unit
                    else -> {
                        val parts = line.split(Regex("\\s+"))
                        if (parts.size < 3) {
                            return AppResult.Error(AppError.Validation("Malformed RGB triplet on line $lineCount"))
                        }
                        val r = parts[0].toFloatOrNull()
                        val g = parts[1].toFloatOrNull()
                        val b = parts[2].toFloatOrNull()
                        if (r == null || g == null || b == null || !r.isFinite() || !g.isFinite() || !b.isFinite()) {
                            return AppResult.Error(AppError.Validation("Non-finite RGB value on line $lineCount"))
                        }
                        floats.add(r.coerceIn(-4f, 4f))
                        floats.add(g.coerceIn(-4f, 4f))
                        floats.add(b.coerceIn(-4f, 4f))
                    }
                }
            }

            if (size3d != null && size1d != null) {
                return AppResult.Error(AppError.Validation("LUT cannot declare both 1D and 3D sizes"))
            }
            val is3D = size3d != null
            val dim = size3d ?: size1d ?: return AppResult.Error(AppError.Validation("Missing LUT_3D_SIZE or LUT_1D_SIZE header"))
            val expectedEntries = if (is3D) dim * dim * dim else dim
            val expectedFloats = expectedEntries * 3
            if (floats.size != expectedFloats) {
                return AppResult.Error(
                    AppError.Validation("Expected ${expectedEntries} RGB entries for size $dim, found ${floats.size / 3}")
                )
            }
            for (i in 0..2) {
                if (domainMax[i] <= domainMin[i]) {
                    return AppResult.Error(AppError.Validation("DOMAIN_MAX must exceed DOMAIN_MIN"))
                }
            }
            AppResult.Success(
                CubeLutData(
                    title = title,
                    dimension = dim,
                    is3D = is3D,
                    domainMin = domainMin,
                    domainMax = domainMax,
                    rgbData = floats.toFloatArray()
                )
            )
        } catch (t: Throwable) {
            AppResult.Error(AppError.Unknown("Failed to parse .cube LUT: ${t.message}", t))
        }
    }
}
