package com.example.homeservice.ui.customer

import android.content.Context
import android.view.LayoutInflater
import com.example.homeservice.data.model.Promotion
import com.example.homeservice.databinding.DialogPromotionDetailBinding
import com.google.android.material.bottomsheet.BottomSheetDialog

object PromotionDetailDialog {

    fun show(
        context: Context,
        promo: Promotion,
        isSaved: Boolean = false,
        isUsed: Boolean = false,
        primaryLabelOverride: String? = null,
        onSave: (() -> Unit)? = null,
        onOpenVouchers: (() -> Unit)? = null,
        onPrimaryAction: (() -> Unit)? = null
    ) {
        val dialog = BottomSheetDialog(context)
        val b = DialogPromotionDetailBinding.inflate(LayoutInflater.from(context))
        dialog.setContentView(b.root)

        val code = promo.code.trim().uppercase()
        b.tvDetailCode.text = code.ifBlank { "ƯU ĐÃI" }
        b.tvDetailValue.text = if (promo.discountValue > 0.0) {
            formatPromoValue(promo)
        } else {
            "Đã sử dụng"
        }
        b.tvDetailTitle.text = promo.title.ifBlank { "Ưu đãi HomeService" }
        b.tvDetailDescription.text = promo.description.ifBlank {
            "Áp dụng giảm giá trực tiếp khi đặt dịch vụ trên ứng dụng HomeService."
        }

        when {
            isUsed -> {
                b.btnDetailAction.text = "Đã sử dụng"
                b.btnDetailAction.isEnabled = false
            }
            primaryLabelOverride != null -> {
                b.btnDetailAction.text = primaryLabelOverride
                b.btnDetailAction.isEnabled = true
                b.btnDetailAction.setOnClickListener {
                    dialog.dismiss()
                    onPrimaryAction?.invoke()
                }
            }
            isSaved -> {
                b.btnDetailAction.text = "Xem Voucher của tôi"
                b.btnDetailAction.isEnabled = true
                b.btnDetailAction.setOnClickListener {
                    dialog.dismiss()
                    onOpenVouchers?.invoke()
                }
            }
            else -> {
                b.btnDetailAction.text = "Lưu vào Voucher"
                b.btnDetailAction.isEnabled = true
                b.btnDetailAction.setOnClickListener {
                    dialog.dismiss()
                    onSave?.invoke()
                }
            }
        }

        b.btnDetailClose.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }
}
