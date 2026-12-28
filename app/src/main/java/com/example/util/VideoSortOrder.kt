package com.example.util

import com.example.data.local.entity.MediaItemEntity
import java.util.Locale

enum class VideoSortOrder(val label: String) {
    NAME_ASC("Nama A-Z"),
    NAME_DESC("Nama Z-A"),
    SIZE_DESC("Terbesar"),
    SIZE_ASC("Terkecil"),
    DATE_DESC("Terbaru"),
    DATE_ASC("Terlama"),
    DURATION_DESC("Durasi");

    companion object {
        fun fromStored(value: String?): VideoSortOrder {
            return entries.firstOrNull { it.name == value } ?: NAME_ASC
        }
    }
}

object MediaSorter {

    private val SIZE_REGEX = Regex("([0-9]+(?:[.,][0-9]+)?)\\s*(B|KB|MB|GB|TB)", RegexOption.IGNORE_CASE)

    fun parseSizeToBytes(formatted: String?): Long {
        if (formatted.isNullOrBlank()) return 0L
        val match = SIZE_REGEX.find(formatted.trim()) ?: return 0L
        val rawNumber = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return 0L
        val unit = match.groupValues[2].uppercase(Locale.ROOT)
        val multiplier = when (unit) {
            "TB" -> 1024.0 * 1024.0 * 1024.0 * 1024.0
            "GB" -> 1024.0 * 1024.0 * 1024.0
            "MB" -> 1024.0 * 1024.0
            "KB" -> 1024.0
            else -> 1.0
        }
        return (rawNumber * multiplier).toLong().coerceAtLeast(0L)
    }

    fun sort(
        items: List<MediaItemEntity>,
        order: VideoSortOrder,
        nameExtractor: (MediaItemEntity) -> String = { it.title.ifBlank { it.fileUri.substringAfterLast('/') } }
    ): List<MediaItemEntity> {
        return when (order) {
            VideoSortOrder.NAME_ASC -> items.sortedWith { a, b ->
                NaturalOrderComparator.compare(nameExtractor(a), nameExtractor(b))
            }
            VideoSortOrder.NAME_DESC -> items.sortedWith { a, b ->
                NaturalOrderComparator.compare(nameExtractor(b), nameExtractor(a))
            }
            VideoSortOrder.SIZE_DESC -> items.sortedWith(
                compareByDescending<MediaItemEntity> { parseSizeToBytes(it.fileSizeFormatted) }
                    .thenComparator { a, b -> NaturalOrderComparator.compare(nameExtractor(a), nameExtractor(b)) }
            )
            VideoSortOrder.SIZE_ASC -> items.sortedWith(
                compareBy<MediaItemEntity> { parseSizeToBytes(it.fileSizeFormatted) }
                    .thenComparator { a, b -> NaturalOrderComparator.compare(nameExtractor(a), nameExtractor(b)) }
            )
            VideoSortOrder.DATE_DESC -> items.sortedWith(
                compareByDescending<MediaItemEntity> { it.dateAdded }
                    .thenComparator { a, b -> NaturalOrderComparator.compare(nameExtractor(a), nameExtractor(b)) }
            )
            VideoSortOrder.DATE_ASC -> items.sortedWith(
                compareBy<MediaItemEntity> { it.dateAdded }
                    .thenComparator { a, b -> NaturalOrderComparator.compare(nameExtractor(a), nameExtractor(b)) }
            )
            VideoSortOrder.DURATION_DESC -> items.sortedWith(
                compareByDescending<MediaItemEntity> { it.durationMs }
                    .thenComparator { a, b -> NaturalOrderComparator.compare(nameExtractor(a), nameExtractor(b)) }
            )
        }
    }
}
