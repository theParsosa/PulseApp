package com.pulse.domain.model

sealed class AppError(val userMessageFa: String) {
    data object Offline : AppError("اتصال اینترنت برقرار نیست؛ تغییرات به‌صورت آفلاین ذخیره شدند.")
    data object SessionExpired : AppError("نشست کاربری منقضی شده است. لطفاً دوباره وارد شوید.")
    data object SyncConflict : AppError("تداخل همگام‌سازی رخ داد؛ ادغام خودکار انجام شد.")
    data class PermissionRequired(val permissionName: String) :
        AppError("برای این قابلیت دسترسی $permissionName لازم است.")
    data class StorageError(val detail: String) :
        AppError("خطا در خواندن یا نوشتن اطلاعات: $detail")
    data class Unknown(val detail: String) :
        AppError("خطای غیرمنتظره: $detail")
}
