package com.example.homeservice.utils

import com.example.homeservice.R

/**
 * Tap trung toan bo URL anh goc tren Cloudinary (cloud fbqfrdpl)
 * va drawable noi bo du phong de giao dien hien thi tuc thi, khong bi trang.
 */
object ImageDefaults {
    // Banners
    const val URL_HERO_CUSTOMER =
        "https://res.cloudinary.com/fbqfrdpl/image/upload/v1798212825/homeservice/banners/hero_customer.jpg"
    const val URL_HERO_PROVIDER =
        "https://res.cloudinary.com/fbqfrdpl/image/upload/v1798212848/homeservice/banners/hero_provider.jpg"
    const val URL_HERO_ADMIN =
        "https://res.cloudinary.com/fbqfrdpl/image/upload/v1798212827/homeservice/banners/hero_admin.jpg"

    // Categories
    const val URL_CAT_AC =
        "https://res.cloudinary.com/fbqfrdpl/image/upload/v1798212829/homeservice/categories/cat_ac.jpg"
    const val URL_CAT_CLEANING =
        "https://res.cloudinary.com/fbqfrdpl/image/upload/v1798212831/homeservice/categories/cat_cleaning.jpg"
    const val URL_CAT_ELECTRIC =
        "https://res.cloudinary.com/fbqfrdpl/image/upload/v1798212833/homeservice/categories/cat_electric.jpg"
    const val URL_CAT_APPLIANCE =
        "https://res.cloudinary.com/fbqfrdpl/image/upload/v1798212834/homeservice/categories/cat_appliance.jpg"
    const val URL_CAT_REPAIR =
        "https://res.cloudinary.com/fbqfrdpl/image/upload/v1798212836/homeservice/categories/cat_repair.jpg"

    // Services
    const val URL_SVC_AC_REPAIR =
        "https://res.cloudinary.com/fbqfrdpl/image/upload/v1798212838/homeservice/services/svc_ac_repair.jpg"
    const val URL_SVC_SOFA =
        "https://res.cloudinary.com/fbqfrdpl/image/upload/v1798212840/homeservice/services/svc_sofa.jpg"
    const val URL_SVC_KITCHEN =
        "https://res.cloudinary.com/fbqfrdpl/image/upload/v1798212842/homeservice/services/svc_kitchen.jpg"
    const val URL_SVC_PLUMBING =
        "https://res.cloudinary.com/fbqfrdpl/image/upload/v1798212844/homeservice/services/svc_plumbing.jpg"
    const val URL_SVC_FRIDGE =
        "https://res.cloudinary.com/fbqfrdpl/image/upload/v1798212846/homeservice/services/svc_fridge.jpg"

    fun categoryUrl(name: String): String {
        val n = name.lowercase()
        return when {
            n.contains("lạnh") || n.contains("điều hòa") || n.contains("máy lạnh") -> URL_CAT_AC
            n.contains("sofa") || n.contains("nệm") || n.contains("thảm") || n.contains("rèm") -> URL_SVC_SOFA
            n.contains("bếp") || n.contains("hút mùi") -> URL_SVC_KITCHEN
            n.contains("ống nước") || n.contains("nước") -> URL_SVC_PLUMBING
            n.contains("vệ sinh") || n.contains("dọn") || n.contains("giặt") -> URL_CAT_CLEANING
            n.contains("điện") -> URL_CAT_ELECTRIC
            n.contains("gia dụng") || n.contains("máy giặt") || n.contains("tủ lạnh") -> URL_CAT_APPLIANCE
            else -> URL_CAT_REPAIR
        }
    }

    fun categoryDrawable(name: String): Int {
        val n = name.lowercase()
        return when {
            n.contains("lạnh") || n.contains("điều hòa") || n.contains("máy lạnh") -> R.drawable.img_cat_ac
            n.contains("sofa") || n.contains("nệm") || n.contains("thảm") || n.contains("rèm") -> R.drawable.img_svc_sofa
            n.contains("bếp") || n.contains("hút mùi") -> R.drawable.img_svc_kitchen
            n.contains("ống nước") || n.contains("nước") -> R.drawable.img_svc_plumbing
            n.contains("vệ sinh") || n.contains("dọn") || n.contains("giặt") -> R.drawable.img_cat_cleaning
            n.contains("điện") -> R.drawable.img_cat_electric
            n.contains("gia dụng") || n.contains("máy giặt") || n.contains("tủ lạnh") -> R.drawable.img_cat_appliance
            else -> R.drawable.img_cat_repair
        }
    }

    fun serviceUrl(serviceName: String, categoryName: String = ""): String {
        val s = serviceName.lowercase()
        return when {
            s.contains("sofa") || s.contains("nệm") || s.contains("thảm") || s.contains("rèm") -> URL_SVC_SOFA
            s.contains("bếp") || s.contains("hút mùi") || s.contains("lò") -> URL_SVC_KITCHEN
            s.contains("tủ lạnh") -> URL_SVC_FRIDGE
            s.contains("máy giặt") -> URL_CAT_APPLIANCE
            s.contains("vệ sinh máy lạnh") -> URL_CAT_AC
            s.contains("máy lạnh") || s.contains("bơm gas") || s.contains("di dời") -> URL_SVC_AC_REPAIR
            s.contains("ống nước") || s.contains("vòi") || s.contains("thông tắc") ||
                s.contains("bồn cầu") || s.contains("chậu rửa") -> URL_SVC_PLUMBING
            s.contains("điện") || s.contains("ổ cắm") || s.contains("aptomat") ||
                s.contains("đèn") || s.contains("quạt") -> URL_CAT_ELECTRIC
            s.contains("vệ sinh") || s.contains("lau dọn") || s.contains("kính") -> URL_CAT_CLEANING
            s.contains("khoan") || s.contains("lắp") || s.contains("kệ") ||
                s.contains("tivi") || s.contains("khóa") || s.contains("bản lề") -> URL_CAT_REPAIR
            else -> categoryUrl(categoryName)
        }
    }

    fun serviceDrawable(serviceName: String, categoryName: String = ""): Int {
        val s = serviceName.lowercase()
        return when {
            s.contains("sofa") || s.contains("nệm") || s.contains("thảm") || s.contains("rèm") -> R.drawable.img_svc_sofa
            s.contains("bếp") || s.contains("hút mùi") || s.contains("lò") -> R.drawable.img_svc_kitchen
            s.contains("tủ lạnh") -> R.drawable.img_svc_fridge
            s.contains("máy giặt") -> R.drawable.img_cat_appliance
            s.contains("vệ sinh máy lạnh") -> R.drawable.img_cat_ac
            s.contains("máy lạnh") || s.contains("bơm gas") || s.contains("di dời") -> R.drawable.img_svc_ac_repair
            s.contains("ống nước") || s.contains("vòi") || s.contains("thông tắc") ||
                s.contains("bồn cầu") || s.contains("chậu rửa") -> R.drawable.img_svc_plumbing
            s.contains("điện") || s.contains("ổ cắm") || s.contains("aptomat") ||
                s.contains("đèn") || s.contains("quạt") -> R.drawable.img_cat_electric
            s.contains("vệ sinh") || s.contains("lau dọn") || s.contains("kính") -> R.drawable.img_cat_cleaning
            s.contains("khoan") || s.contains("lắp") || s.contains("kệ") ||
                s.contains("tivi") || s.contains("khóa") || s.contains("bản lề") -> R.drawable.img_cat_repair
            else -> categoryDrawable(categoryName)
        }
    }
}
