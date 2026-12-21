package de.andi1984.cadence.ui.shopping

import java.net.URLEncoder

/** How a site is filed on the shopping card (ADR 0012): brochure offers, then online shops. */
enum class ShoppingSearchGroup { OFFERS, SHOPS }

/**
 * One site "Find items online" can open a search on — a plain search URL and nothing else
 * (ADR 0012), exactly like the gift catalog (ADR 0010): nothing is fetched, nothing leaves the
 * device until the user taps, and **no affiliate or tracking parameter belongs in a template**,
 * which `ShoppingSearchSitesTest` pins. [name] is the site's brand name, shown as it is in every
 * language.
 *
 * @property id stable key the menus and the ViewModel pass around; never rename one.
 * @property urlTemplate contains `{q}` exactly once, where the percent-encoded query goes.
 */
data class ShoppingSearchSite(
    val id: String,
    val name: String,
    val group: ShoppingSearchGroup,
    val urlTemplate: String,
) {
    /** The site's search URL for [query]: UTF-8, percent-encoded, spaces as `%20`. */
    fun urlFor(query: String): String =
        urlTemplate.replace(SHOPPING_QUERY_PLACEHOLDER, encodeShoppingQuery(query))
}

/** The fixed catalog the card and the desktop menu and palette read. */
object ShoppingSearchSites {
    val all: List<ShoppingSearchSite> = listOf(
        ShoppingSearchSite(
            id = "kaufda",
            name = "kaufda",
            group = ShoppingSearchGroup.OFFERS,
            // The search page, not `/Angebote/{slug}`: those are a fixed, case-sensitive set of
            // category pages, and most item titles (`milch`, `Käse`) 404 there.
            urlTemplate = "https://www.kaufda.de/search?query={q}",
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
            urlTemplate = "https://filiale.kaufland.de/suche.html?q={q}",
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

/**
 * What a shopping item is searched for: the title without a leading quantity — `2x Milch`,
 * `500 g Mehl` and `3 Äpfel` search for `Milch`, `Mehl` and `Äpfel`. A shop's search knows
 * nothing about how many the list wants, and on kaufda the number would become part of the path
 * slug (`2-Milch`) and miss the offer page. Only a *leading* amount is taken: `Vollmilch 1,5 %`
 * stays whole, because there the number names the product. The card shows the query it will
 * send, so a wrong guess is visible before anything is opened; a title that would be left empty
 * is searched for whole.
 */
fun shoppingSearchQuery(title: String): String {
    val trimmed = title.trim().replace(WHITESPACE, " ")
    val rest = LEADING_QUANTITY.find(trimmed)?.let { trimmed.substring(it.range.last + 1) }
    return rest?.trim()?.ifEmpty { null } ?: trimmed
}

private val WHITESPACE = Regex("\\s+")

/**
 * A number (`2`, `1,5`, `0.5`), then either an `x`/`×` or a unit, then whitespace. Units are
 * spelled out rather than matched as "any short word", so `3 Äpfel` loses only its `3` and
 * `2 Pck. Butter` loses `2 Pck.`; a unit or `x` that is only the start of a word (`2 Lauch`,
 * `1 Xylit`) backtracks to the bare number. No `\b` and no inline flag (see Localisation in
 * CLAUDE.md): the pattern compiles the same under ICU and `java.util.regex`.
 */
private val LEADING_QUANTITY = Regex(
    "^\\d+(?:[.,]\\d+)?\\s*(?:[x×]|(?:" +
        "kg|g|mg|l|ml|cl|dl|liter|litre|stk|stück|st|pck|pkg|pack|packung|packungen|dose|dosen|" +
        "flasche|flaschen|glas|gläser|bund|becher|beutel|tüte|tüten|pcs|pc|pieces?|cans?|" +
        "bottles?|packs?|bags?|jars?|lbs?|oz)\\.?)?\\s+",
    RegexOption.IGNORE_CASE,
)

internal fun encodeShoppingQuery(query: String): String =
    URLEncoder.encode(query.trim(), Charsets.UTF_8).replace("+", "%20")
