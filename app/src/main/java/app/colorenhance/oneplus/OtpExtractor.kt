package app.colorenhance.oneplus

import java.text.Normalizer
import java.util.regex.Pattern

/**
 * Extracts one-time verification codes (OTP) locally on device.
 * Requires an explicit verification keyword nearby so prices, dates, or order IDs are ignored.
 */
object OtpExtractor {
    private val KEYWORD_PATTERN: Pattern = Pattern.compile(
        "(?:確認|認証|検証|セキュリティ|ログイン|サインイン|ワンタイム|アクセス|二段階|2段階)用?(?:コード|番号|キー|パスワード)" +
            "|ワンタイムパス|パスコード|(?<!クーポン|キャンペーン|紹介|招待|商品|郵便|QR|バー)コード(?=は|:|：|が|\\s)" +
            "|验证码|驗證碼|校验码|动态码|인증번호" +
            "|\\b(?:verification|security|confirmation|log-?in|sign-?in|access|authentication|auth|one[- ]time|2fa|two-factor)[ -]?(?:code|pin|password|passcode)\\b" +
            "|\\botp\\b|\\bpasscode\\b|\\byour\\b.{0,30}?\\bcode\\b|(?<!coupon |promo |discount |referral )\\bcode(?= is\\b|:)",
        Pattern.CASE_INSENSITIVE
    )

    private val CODE_PATTERN: Pattern = Pattern.compile(
        "(?<![0-9A-Za-z¥$#+/=_@])(?<![0-9][-:.,])(?:[A-Z]{1,3}-)?([0-9]{3}[ -][0-9]{3}|[0-9]{4,8}|(?=[A-Z]*[0-9])(?=[0-9]*[A-Z])[A-Z0-9]{5,8})" +
            "(?![0-9A-Za-z]|[-/:.][0-9]|,[0-9]{3}(?![0-9])|[ -][0-9]{3}|\\s?(?:円|元|年|月|日|時|分|秒|%|ドル|ポイント|件|回|人|個|USD|JPY))"
    )

    private val EXCLUDE_PREFIX_PATTERN: Pattern = Pattern.compile(
        "(?:注文|問い?合わ?せ|会員|口座|電話|予約|伝票|追跡|郵便|order|account|ending in|末尾|下\\s?4\\s?桁)[^0-9]{0,8}$",
        Pattern.CASE_INSENSITIVE
    )

    @Volatile
    private var lastCode: String? = null

    @Volatile
    private var lastCodeTimeMs: Long = 0L

    fun extract(vararg parts: CharSequence?): String? {
        val sb = StringBuilder()
        for (part in parts) {
            if (!part.isNullOrBlank()) {
                val str = part.toString().trim()
                if (sb.indexOf(str) < 0) {
                    sb.append(str).append('\n')
                }
            }
        }
        if (sb.isEmpty() || sb.length > 4000) return null

        val normalized = Normalizer.normalize(sb, Normalizer.Form.NFKC)
        var best: String? = null
        var bestScore = Int.MAX_VALUE

        val codeMatcher = CODE_PATTERN.matcher(normalized)
        while (codeMatcher.find()) {
            val prefixStart = (codeMatcher.start() - 20).coerceAtLeast(0)
            val before = normalized.substring(prefixStart, codeMatcher.start())
            if (EXCLUDE_PREFIX_PATTERN.matcher(before).find()) continue

            val keyMatcher = KEYWORD_PATTERN.matcher(normalized)
            while (keyMatcher.find()) {
                val gap = when {
                    codeMatcher.start() >= keyMatcher.end() -> codeMatcher.start() - keyMatcher.end()
                    keyMatcher.start() >= codeMatcher.end() -> keyMatcher.start() - codeMatcher.end() + 5
                    else -> -1
                }
                if (gap in 0..90 && gap < bestScore) {
                    bestScore = gap
                    best = codeMatcher.group(1)?.replace(Regex("[ -]"), "")
                }
            }
        }
        return best
    }

    /** Formats e.g. "482910" as "482 910" for instant visual reading on the capsule. */
    fun formatSpaced(code: String): String {
        if (code.length < 6) return code
        val half = (code.length + 1) / 2
        return code.substring(0, half) + " " + code.substring(half)
    }

    /** Deduplicates the same OTP arriving via both SMS receiver and NotificationListener within 15s. */
    @Synchronized
    fun shouldDispatchRecently(code: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (code == lastCode && nowMs - lastCodeTimeMs < 15_000L) {
            return false
        }
        lastCode = code
        lastCodeTimeMs = nowMs
        return true
    }
}
