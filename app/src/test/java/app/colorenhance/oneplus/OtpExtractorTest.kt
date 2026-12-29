package app.colorenhance.oneplus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OtpExtractorTest {

    @Test
    fun extractsJapaneseOtpCodes() {
        assertEquals(
            "482910",
            OtpExtractor.extract("Google", "Google 確認コードは G-482910 です。")
        )
        assertEquals(
            "839201",
            OtpExtractor.extract("認証コード：839 201（有効期限10分）")
        )
        assertEquals(
            "1948",
            OtpExtractor.extract("ワンタイムパスワードは 1948 です。他人に教えないでください。")
        )
    }

    @Test
    fun extractsChineseAndEnglishOtpCodes() {
        assertEquals(
            "753190",
            OtpExtractor.extract("【一加】您的验证码为 753190，5分钟内有效。")
        )
        assertEquals(
            "920411",
            OtpExtractor.extract("Your verification code is 920411. Do not share it.")
        )
        assertEquals(
            "AB92K1",
            OtpExtractor.extract("Security code: AB92K1 for your login")
        )
    }

    @Test
    fun ignoresPricesDatesAndAccountNumbers() {
        assertNull(OtpExtractor.extract("お支払い金額は 4820円 です。"))
        assertNull(OtpExtractor.extract("カード末尾 1234 で決済が完了しました。確認コード不要"))
        assertNull(OtpExtractor.extract("注文番号 48291055 の発送が完了しました。"))
    }

    @Test
    fun formatsSpacedCodeCleanly() {
        assertEquals("482 910", OtpExtractor.formatSpaced("482910"))
        assertEquals("1948", OtpExtractor.formatSpaced("1948"))
    }

    @Test
    fun deduplicatesWithinFifteenSeconds() {
        val t0 = 1_000_000L
        assertTrue(OtpExtractor.shouldDispatchRecently("112233", t0))
        assertFalse(OtpExtractor.shouldDispatchRecently("112233", t0 + 5_000L))
        assertTrue(OtpExtractor.shouldDispatchRecently("112233", t0 + 16_000L))
    }
}
