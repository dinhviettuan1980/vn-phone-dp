package vn.tuandv.phoneintel

import java.text.Normalizer

object Brandnames {
    /** Same preset list as the iOS app. Best-effort spellings; matching is normalized. */
    val presets: List<Pair<String, List<String>>> = listOf(
        "Ngân hàng" to listOf(
            "Vietcombank", "VietinBank", "BIDV", "Agribank", "Techcombank", "MBBank",
            "ACB", "VPBank", "TPBank", "Sacombank", "HDBank", "SHB", "VIB", "MSB",
            "OCB", "SeABank", "LPBank", "Eximbank", "NamABank", "BacABank", "Cake",
        ),
        "Ví & thanh toán" to listOf("MoMo", "ZaloPay", "VNPAY", "ShopeePay", "ViettelMoney", "VNPTMoney"),
        "Nhà mạng" to listOf("Viettel", "VinaPhone", "MobiFone", "Vietnamobile"),
        "Dịch vụ & cơ quan" to listOf(
            "Grab", "Shopee", "Lazada", "Zalo", "Google", "Apple",
            "VNeID", "BHXH", "EVN", "GHN", "GHTK",
        ),
    )

    /** "Viet-combank " / "VIETCOMBANK" / "Điện lực" -> "VIETCOMBANK" / "DIENLUC". */
    fun normalize(name: String): String =
        Normalizer.normalize(name.replace('đ', 'd').replace('Đ', 'D'), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .uppercase()
            .filter { it.isLetterOrDigit() }

    /** A sender ID with any letter is a brandname, not a phone number / short code. */
    fun isBrandname(sender: String): Boolean = sender.any { it.isLetter() }
}

object Phones {
    /** "0912 345 678" / "+84912345678" / "84912345678" -> "84912345678" (matches the API export). */
    fun toDigits84(raw: String): String {
        val d = raw.filter { it.isDigit() }
        return when {
            raw.trim().startsWith("+") -> d
            d.startsWith("84") && d.length >= 11 -> d
            d.startsWith("0") -> "84" + d.drop(1)
            else -> d
        }
    }

    /** "84336128333" -> "0336128333" (how Vietnamese users read numbers). */
    fun display(digits: String): String = if (digits.startsWith("84")) "0" + digits.drop(2) else digits
}
