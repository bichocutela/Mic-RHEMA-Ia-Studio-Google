package com.aistudio.micrhema

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal enum class CentralCategory(val label: String) {
    ANNOUNCEMENT("Comunicados"),
    PASTORAL("Palavra pastoral"),
    MATERIAL("Materiais"),
    AGENDA("Agenda")
}

internal data class CentralPost(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val category: CentralCategory = CentralCategory.ANNOUNCEMENT,
    val link: String = "",
    val published: Boolean = false,
    val publishAt: Long = 0L,
    val highlight: Boolean = true,
    val eventAt: Long = 0L
)

internal object MemberCentralPolicy {
    private fun formatter() = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")).apply {
        isLenient = false
        timeZone = TimeZone.getTimeZone("America/Fortaleza")
    }
    fun parseDate(value: String): Long? {
        val clean = value.trim()
        if (!Regex("[0-9]{2}/[0-9]{2}/[0-9]{4} [0-9]{2}:[0-9]{2}").matches(clean)) return null
        return runCatching { formatter().parse(clean)?.time }.getOrNull()
    }
    fun dateLabel(epoch: Long): String = formatter().format(Date(epoch))
    fun canRead(approvedAccount: Boolean, authorizedChurchMember: Boolean): Boolean =
        approvedAccount && authorizedChurchMember
    fun visible(post: CentralPost, now: Long): Boolean = post.published && post.publishAt <= now
    fun validLink(value: String): Boolean = value.isBlank() || runCatching {
        val uri = java.net.URI(value.trim())
        uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank() && uri.userInfo == null
    }.getOrDefault(false)
    fun ordered(items: List<CentralPost>, category: CentralCategory?): List<CentralPost> =
        items.filter { category == null || it.category == category }
            .sortedWith(compareByDescending<CentralPost> { it.highlight }.thenByDescending { it.publishAt })
}
