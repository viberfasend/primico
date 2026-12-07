package de.andi1984.cadence.ui.gifts

import de.andi1984.cadence.domain.parse.QuickAddLexicon
import java.net.URLEncoder
import java.util.Locale

/**
 * How a site in "Find online" is filed on the card (#263): price comparison on its own row,
 * deals and shops together on the next.
 */
enum class GiftSearchGroup { PRICE, DEALS, SHOP }

/**
 * One site "Find online" can open a search on — a plain search URL and nothing else (#261).
 *
 * There is no API behind any of these: idealo, Geizhals, Amazon and eBay only hand out partner
 * credentials, which an open-source client cannot embed, and mydealz has none at all. So the app
 * never fetches a price or a result; it opens the site's own search page in the browser, and
 * nothing leaves the device until the user taps. **No affiliate or tracking parameter belongs in
 * a template**, which `GiftSearchSitesTest` pins.
 *
 * [name] is the site's own brand name and is shown as it is in every language — it is a proper
 * noun, not prose, which is why it may live here rather than in `strings.xml`.
 *
 * @property id stable key stored in `CadenceSettings.giftSearchSites`; never rename one.
 * @property locales the app languages the site is meant for — what Settings orders by.
 * @property urlTemplate contains `{q}` exactly once, where the percent-encoded query goes.
 * @property regionalTemplates a template per app language where the site has a regional host
 *   (Google Shopping on `google.de` for German); [urlTemplate] answers every other language.
 */
data class GiftSearchSite(
    val id: String,
    val name: String,
    val group: GiftSearchGroup,
    val locales: Set<String>,
    val urlTemplate: String,
    val regionalTemplates: Map<String, String> = emptyMap(),
) {
    /** This site with [urlTemplate] resolved for [locale]'s language. */
    fun localizedFor(locale: Locale): GiftSearchSite =
        regionalTemplates[locale.language]?.let { copy(urlTemplate = it) } ?: this
}

/** The site's search URL for [query]: UTF-8, percent-encoded, spaces as `%20` rather than `+`. */
fun GiftSearchSite.urlFor(query: String): String =
    urlTemplate.replace(QUERY_PLACEHOLDER, encodeGiftQuery(query))

/** What a template marks the query with. */
const val QUERY_PLACEHOLDER = "{q}"

/**
 * `URLEncoder` is form encoding — it writes a space as `+` — and some of these sites read a `+`
 * in the query as a literal plus. A literal `+` in the input is encoded as `%2B` first, so
 * turning every remaining `+` into `%20` cannot touch one.
 */
internal fun encodeGiftQuery(query: String): String =
    URLEncoder.encode(query, Charsets.UTF_8).replace("+", "%20")

/**
 * The catalog, as the epic's research table lists it (#261) — the single source the card, the
 * desktop menu, the palette and Settings all read.
 */
object GiftSearchSites {

    val all: List<GiftSearchSite> = listOf(
        GiftSearchSite(
            id = "idealo",
            name = "idealo",
            group = GiftSearchGroup.PRICE,
            locales = setOf("de"),
            urlTemplate = "https://www.idealo.de/preisvergleich/MainSearchProductCategory.html?q={q}",
        ),
        GiftSearchSite(
            id = "idealo_uk",
            name = "idealo UK",
            group = GiftSearchGroup.PRICE,
            locales = setOf("en"),
            urlTemplate = "https://www.idealo.co.uk/mscat.html?q={q}",
        ),
        GiftSearchSite(
            id = "geizhals",
            name = "Geizhals",
            group = GiftSearchGroup.PRICE,
            locales = setOf("de"),
            urlTemplate = "https://geizhals.de/?fs={q}",
        ),
        GiftSearchSite(
            id = "skinflint",
            name = "Skinflint",
            group = GiftSearchGroup.PRICE,
            locales = setOf("en"),
            urlTemplate = "https://skinflint.co.uk/?fs={q}",
        ),
        GiftSearchSite(
            id = "billiger",
            name = "billiger.de",
            group = GiftSearchGroup.PRICE,
            locales = setOf("de"),
            urlTemplate = "https://www.billiger.de/search?searchstring={q}",
        ),
        GiftSearchSite(
            id = "check24",
            name = "CHECK24",
            group = GiftSearchGroup.PRICE,
            locales = setOf("de"),
            urlTemplate = "https://preisvergleich.check24.de/ul/suche/?q={q}",
        ),
        GiftSearchSite(
            id = "mydealz",
            name = "mydealz",
            group = GiftSearchGroup.DEALS,
            locales = setOf("de"),
            urlTemplate = "https://www.mydealz.de/search?q={q}",
        ),
        GiftSearchSite(
            id = "hotukdeals",
            name = "hotukdeals",
            group = GiftSearchGroup.DEALS,
            locales = setOf("en"),
            urlTemplate = "https://www.hotukdeals.com/search?q={q}",
        ),
        GiftSearchSite(
            id = "amazon_de",
            name = "Amazon.de",
            group = GiftSearchGroup.SHOP,
            locales = setOf("de"),
            urlTemplate = "https://www.amazon.de/s?k={q}",
        ),
        GiftSearchSite(
            id = "amazon_uk",
            name = "Amazon.co.uk",
            group = GiftSearchGroup.SHOP,
            locales = setOf("en"),
            urlTemplate = "https://www.amazon.co.uk/s?k={q}",
        ),
        GiftSearchSite(
            id = "ebay_de",
            name = "eBay",
            group = GiftSearchGroup.SHOP,
            locales = setOf("de"),
            urlTemplate = "https://www.ebay.de/sch/i.html?_nkw={q}",
        ),
        GiftSearchSite(
            id = "google_shopping",
            name = "Google Shopping",
            group = GiftSearchGroup.SHOP,
            locales = setOf("de", "en"),
            urlTemplate = "https://www.google.com/search?tbm=shop&q={q}",
            regionalTemplates = mapOf("de" to "https://www.google.de/search?tbm=shop&q={q}"),
        ),
    )

    private val germanDefaults = setOf("idealo", "geizhals", "billiger", "mydealz", "amazon_de", "google_shopping")
    private val englishDefaults = setOf("idealo_uk", "skinflint", "hotukdeals", "amazon_uk", "google_shopping")

    /** The site with [id], resolved for [locale], or null for an id the catalog no longer has. */
    fun byId(id: String, locale: Locale): GiftSearchSite? =
        all.firstOrNull { it.id == id }?.localizedFor(locale)

    /**
     * Every site, resolved for [locale], the language's own sites first and catalog order kept
     * within each half — what Settings lists, so a German install does not open on the UK sites.
     */
    fun catalog(locale: Locale): List<GiftSearchSite> =
        all.map { it.localizedFor(locale) }
            .sortedBy { if (locale.language in it.locales) 0 else 1 }

    /**
     * What "Find online" offers on this device: [selection] — `CadenceSettings.giftSearchSites`
     * — or the language's defaults when it is null, in catalog order. An id the catalog does not
     * know (a site removed in a later build) is skipped, never an error.
     */
    fun enabled(selection: Set<String>?, locale: Locale): List<GiftSearchSite> {
        val ids = selection ?: defaultGiftSites(locale)
        return all.filter { it.id in ids }.map { it.localizedFor(locale) }
    }

    internal fun defaultsFor(locale: Locale): Set<String> =
        if (locale.language == Locale.GERMAN.language) germanDefaults else englishDefaults
}

/**
 * The ids switched on when the user has not chosen any (`giftSearchSites == null`): the German
 * comparison sites for a German install, the UK ones for every other language. CHECK24 and eBay
 * are in the catalog but off by default.
 */
fun defaultGiftSites(locale: Locale): Set<String> = GiftSearchSites.defaultsFor(locale)

/**
 * [current] with [id] switched over — starting from the language's defaults when nothing has
 * been chosen yet, so the first tap in Settings changes exactly the chip it landed on.
 */
fun toggledGiftSites(current: Set<String>?, id: String, locale: Locale): Set<String> {
    val base = current ?: defaultGiftSites(locale)
    return if (id in base) base - id else base + id
}

/**
 * What a gift title is searched for: the title without a trailing recipient — `Lego Technic für
 * Max` searches for `Lego Technic`. A shop knows nothing about Max, and his name only narrows
 * the results to nothing.
 *
 * The recipient is the lexicon's [QuickAddLexicon.giftFor] word followed by one or two words
 * that each start with a capital letter, at the very end of the title. The capital is what keeps
 * `Case for iPhone 15` whole; the price is that a lower-case `for mum` is left in, and a German
 * noun after `für` (`Halterung für Fahrrad`) is taken for a name. The card shows the query it
 * will send, so a wrong guess is visible before anything is opened. A title that would be left
 * empty is searched for whole.
 */
fun giftSearchQuery(title: String, lexicon: QuickAddLexicon): String {
    val words = title.trim().split(WHITESPACE).filter { it.isNotEmpty() }
    if (words.size < 3) return words.joinToString(" ")
    val forIndex = (words.size - 2 downTo maxOf(1, words.size - 3)).firstOrNull { index ->
        words[index].lowercase() in lexicon.giftFor &&
            words.subList(index + 1, words.size).all { it.first().isUpperCase() }
    } ?: return words.joinToString(" ")
    val kept = words.subList(0, forIndex).joinToString(" ").trimEnd(*TRAILING_PUNCTUATION)
    return kept.ifBlank { words.joinToString(" ") }
}

private val WHITESPACE = Regex("\\s+")

private val TRAILING_PUNCTUATION = charArrayOf(',', ';', ':', '-', '–', '—', ' ')
