package dev.tgcloud.core

/** Official Telegram upload limits — never bypassed. */
object Limits {
    const val FREE: Long = 2L * 1024 * 1024 * 1024      // 2 GB
    const val PREMIUM: Long = 4L * 1024 * 1024 * 1024   // 4 GB (Telegram Premium)

    fun max(premium: Boolean): Long = if (premium) PREMIUM else FREE
    fun ok(size: Long, premium: Boolean): Boolean = size in 1..max(premium)
    fun limitLabel(premium: Boolean): String = if (premium) "4 GB" else "2 GB"
}
