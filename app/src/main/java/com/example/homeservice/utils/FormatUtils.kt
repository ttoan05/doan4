package com.example.homeservice.utils

import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FormatUtils {
    private val vndLocale = Locale("vi", "VN")
    private val dateTimeFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", vndLocale)
    private val dateFormat = SimpleDateFormat("dd/MM/yyyy", vndLocale)

    fun formatCurrency(amount: Double): String {
        val formatter = NumberFormat.getNumberInstance(vndLocale)
        return "${formatter.format(amount.toLong())} đ"
    }

    fun formatTimestamp(timestamp: Timestamp?): String {
        if (timestamp == null) return "—"
        return dateTimeFormat.format(timestamp.toDate())
    }

    fun formatDate(date: Date): String {
        return dateFormat.format(date)
    }

    fun formatDateTime(date: Date): String {
        return dateTimeFormat.format(date)
    }

    fun bookingStatusLabel(status: String, completionRequested: Boolean = false): String {
        return when (status) {
            Constants.BOOKING_PENDING -> "Chờ thợ nhận"
            Constants.BOOKING_ACCEPTED -> "Đã nhận đơn"
            Constants.BOOKING_IN_PROGRESS -> if (completionRequested) "Chờ xác nhận hoàn thành" else "Đang thực hiện"
            Constants.BOOKING_COMPLETED -> "Hoàn thành"
            Constants.BOOKING_REJECTED -> "Đã từ chối"
            Constants.BOOKING_CANCELLED -> "Đã hủy"
            else -> status
        }
    }
}
