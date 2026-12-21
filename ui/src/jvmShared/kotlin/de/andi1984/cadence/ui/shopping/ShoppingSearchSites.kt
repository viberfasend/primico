package de.andi1984.cadence.ui.shopping

import java.net.URLEncoder
import java.text.Normalizer

enum class ShoppingSearchGroup { OFFERS, SHOPS }

enum class ShoppingQueryEncoding { PARAMETER, KAUFDA_PATH }

data class ShoppingSearchSite(
    val id: String,
    val name: String,
    val group: ShoppingSearchGroup,
    val urlTemplate: String,
    val queryEncoding: ShoppingQueryEncoding = ShoppingQueryEncoding.PARAMETER,
) {
    fun urlFor(query: String): String {
        val encoded = when (queryEncoding) {
            ShoppingQueryEncoding.PARAMETER -> encodeShoppingQuery(query)
            ShoppingQueryEncoding.KAUFDA_PATH -> kaufdaPathQuery(query)
        }
        return urlTemplate.replace(SHOPPING_QUERY_PLACEHOLDER, encoded)
    }
}

object ShoppingSearchSites {
    val all: List<ShoppingSearchSite> = listOf(
        ShoppingSearchSite(
            id = "kaufda",
            name = "kaufda",
            group = ShoppingSearchGroup.OFFERS,
            urlTemplate = "https://www.kaufda.de/Angebote/{q}",
            queryEncoding = ShoppingQueryEncoding.KAUFDA_PATH,
        ),
        ShoppingSearchSite(
            id = "rewe",
            name = "REWE",
            group = ShoppingSearchGroup.SHOPS,
            urlTemplate = "https://shop.rewe.de/productList?search={q}",
        ),
        ShoppingSearchSite(
            id = "kaufland",
            name = "Kaufland",
            group = ShoppingSearchGroup.SHOPS,
            urlTemplate = "https://www.kaufland.de/suche.html?q={q}",
        ),
        ShoppingSearchSite(
            id = "lidl",
            name = "Lidl",
            group = ShoppingSearchGroup.SHOPS,
            urlTemplate = "https://www.lidl.de/de/search?query={q}",
        ),
        ShoppingSearchSite(
            id = "dm",
            name = "dm",
            group = ShoppingSearchGroup.SHOPS,
            urlTemplate = "https://www.dm.de/search?query={q}&searchType=product",
        ),
        ShoppingSearchSite(
            id = "rossmann",
            name = "Rossmann",
            group = ShoppingSearchGroup.SHOPS,
            urlTemplate = "https://www.rossmann.de/de/suche?text={q}",
        ),
    )

    fun byId(id: String): ShoppingSearchSite? = all.firstOrNull { it.id == id }
}

const val SHOPPING_QUERY_PLACEHOLDER = "{q}"

internal fun encodeShoppingQuery(query: String): String =
    URLEncoder.encode(query.trim(), Charsets.UTF_8).replace("+", "%20")

internal fun kaufdaPathQuery(query: String): String {
    val normalized = Normalizer.normalize(
        query.trim()
            .replace("ä", "ae")
            .replace("Ä", "Ae")
            .replace("ö", "oe")
            .replace("Ö", "Oe")
            .replace("ü", "ue")
            .replace("Ü", "Ue")
            .replace("ß", "ss")
            .replace("ẞ", "SS"),
        Normalizer.Form.NFD,
    ).replace(Regex("\\p{M}+"), "")
    val slug = normalized
        .replace(Regex("[^\\p{L}\\p{N}]+"), "-")
        .trim('-')
        .replace(Regex("-+"), "-")
    return URLEncoder.encode(slug, Charsets.UTF_8).replace("+", "%20")
}
