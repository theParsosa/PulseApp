package com.pulse.domain.model

sealed class AppError(
    val errorCode: String,
    @Deprecated("Use AppErrorLocalization in :app")
    val userMessageFa: String,
    val errorDetail: String? = null,
) {
    data object Offline : AppError(
        errorCode = "offline",
        userMessageFa = "اتصال اینترنت برقرار نیست؛ تغییرات به‌صورت آفلاین ذخیره شدند.",
    )

    data object SessionExpired : AppError(
        errorCode = "session_expired",
        userMessageFa = "نشست کاربری منقضی شده است. لطفاً دوباره وارد شوید.",
    )

    data object SyncConflict : AppError(
        errorCode = "sync_conflict",
        userMessageFa = "تداخل همگام‌سازی رخ داد؛ ادغام خودکار انجام شد.",
    )

    data class PermissionRequired(val permissionName: String) : AppError(
        errorCode = "permission_required",
        userMessageFa = "برای این قابلیت دسترسی $permissionName لازم است.",
        errorDetail = permissionName,
    )

    data class StorageError(val detail: String) : AppError(
        errorCode = "storage_error",
        userMessageFa = "خطا در خواندن یا نوشتن اطلاعات: $detail",
        errorDetail = detail,
    )

    data class Unknown(val detail: String) : AppError(
        errorCode = "unknown",
        userMessageFa = "خطای غیرمنتظره: $detail",
        errorDetail = detail,
    )
}
