package radio.icons

import java.util.Locale

private val aliases = mapOf(
    "the united states of america" to "US",
    "united states" to "US",
    "usa" to "US",
    "uk" to "GB",
    "united kingdom" to "GB",
    "russia" to "RU",
    "south korea" to "KR",
    "north korea" to "KP",
    "czech republic" to "CZ",
    "czechia" to "CZ",
    "iran" to "IR",
    "syria" to "SY",
    "vietnam" to "VN",
    "bolivia" to "BO",
    "venezuela" to "VE",
    "tanzania" to "TZ",
    "moldova" to "MD",
    "laos" to "LA",
    "brunei" to "BN",
    "macedonia" to "MK",
    "north macedonia" to "MK",
    "turkey" to "TR",
    "türkiye" to "TR",
    "uae" to "AE",
    "united arab emirates" to "AE",
)

private fun normCountry(x: String): String =
    x.lowercase().replace("&", "and").removePrefix("the ").trim()

fun countryFlag(country: String): String? {
    val input = country.trim()
    if (input.isBlank()) return null
    val n = normCountry(input)
    val code = aliases[input.lowercase()]
        ?: when {
            "macedonia" in n -> "MK"
            "bosnia" in n -> "BA"
            else -> null
        }
        ?: Locale.getISOCountries().firstOrNull {
            normCountry(Locale("", it).getDisplayCountry(Locale.ENGLISH)) == n
        }
        ?: return null
    return code.uppercase().map { String(Character.toChars(it - 'A' + 0x1F1E6)) }.joinToString("")
}
