package com.crossplatform.sdk.domain.model

enum class AppLanguage(val code: String, val displayName: String) {
    ENGLISH("en", "English"),
    SPANISH("es", "Español"),
    FRENCH("fr", "Français"),
    HINDI("hi", "हिंदी"),
    MARATHI("mr", "मराठी"),
    TAMIL("ta", "தமிழ்"),
    MANDARIN("zh", "普通话"),
    VIETNAMESE("vi", "Tiếng Việt"),
    INDONESIAN("id", "Bahasa Indonesia"),
    KOREAN("ko", "한국어"),
    PORTUGUESE("pt", "Português (Brasil)");

    internal companion object {
        /**
         * "pt-BR" or "pt_BR" -> "pt". Strings are stored per language, and Android cannot match
         * them from a code with a region. A language the SDK does not have is returned unchanged.
         */
        fun codeFor(localeCode: String): String {
            val language = localeCode.substringBefore('-').substringBefore('_').lowercase()
            return entries.find { it.code == language }?.code ?: localeCode
        }
    }
}