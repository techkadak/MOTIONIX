package com.motionix.studio.core.common

sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>
    data class Error(val error: AppError) : AppResult<Nothing>
}

inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> = when (this) {
    is AppResult.Success -> AppResult.Success(transform(data))
    is AppResult.Error -> this
}

sealed interface AppError {
    val message: String
    val code: String

    data class Storage(override val message: String, override val code: String = "STORAGE_ERR") : AppError
    data class InsufficientSpace(
        val requiredBytes: Long,
        val availableBytes: Long,
        override val message: String = "Insufficient storage space",
        override val code: String = "LOW_STORAGE"
    ) : AppError

    data class CodecUnsupported(override val message: String, override val code: String = "CODEC_UNSUPPORTED") : AppError
    data class Validation(override val message: String, override val code: String = "VALIDATION_ERR") : AppError
    data class Security(override val message: String, override val code: String = "SECURITY_ERR") : AppError
    data class Network(override val message: String, override val code: String = "NETWORK_ERR") : AppError
    data class Cancelled(override val message: String = "Operation cancelled", override val code: String = "CANCELLED") : AppError
    data class Unknown(override val message: String, val cause: Throwable? = null, override val code: String = "UNKNOWN_ERR") : AppError
}
