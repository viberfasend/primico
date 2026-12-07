package de.andi1984.cadence.ui.gifts

import de.andi1984.cadence.domain.parse.QuickAddLexicon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/**
 * The "Find online" catalog (#263): which URL a tap opens, for which words, on which sites.
 *
 * Pure, and worth pinning closely: a template that drops its query, or an encoding that turns
 * `Lego & Co` into two parameters, opens a search for the wrong thing on a site the user trusts
 * us to have spelled right — and nothing else in the app would notice.
 */
class GiftSearchSitesTest {

    private val german = Locale.GERMAN
    private val english = Locale.ENGLISH

    private fun site(id: String, locale: Locale = german) = GiftSearchSites.byId(id, locale)!!

    // ── Encoding ─────────────────────────────────────────────────────────────────────

    @Test
    fun `a space is encoded as percent-20, never as a plus`() {
        assertEquals("https://www.amazon.de/s?k=Lego%20Technic", site("amazon_de").urlFor("Lego Technic"))
    }

    @Test
    fun `an ampersand cannot start a second parameter`() {
        assertEquals("https://geizhals.de/?fs=Kaffee%20%26%20Tee", site("geizhals").urlFor("Kaffee & Tee"))
    }

    @Test
    fun `umlauts and the euro sign are UTF-8 percent-encoded`() {
        assertEquals("M%C3%BCsli", encodeGiftQuery("Müsli"))
        assertEquals("unter%2050%20%E2%82%AC", encodeGiftQuery("unter 50 €"))
    }

    @Test
    fun `a hash cannot cut the query off as a fragment`() {
        assertEquals("C%23%20Buch", encodeGiftQuery("C# Buch"))
    }

    @Test
    fun `a literal plus survives as percent-2B`() {
        assertEquals("Disney%2B%20Abo", encodeGiftQuery("Disney+ Abo"))
    }

    // ── The catalog ──────────────────────────────────────────────────────────────────

    @Test
    fun `every template carries the placeholder exactly once`() {
        val templates = GiftSearchSites.all.flatMap { listOf(it.urlTemplate) + it.regionalTemplates.values }
        templates.forEach { template ->
            assertEquals(template, 1, template.windowed(QUERY_PLACEHOLDER.length).count { it == QUERY_PLACEHOLDER })
        }
    }

    @Test
    fun `every template is plain https with no affiliate or tracking parameter`() {
        val forbidden = listOf("tag=", "affiliate", "aff_", "ref=", "utm_", "campid", "partner")
        GiftSearchSites.all.flatMap { listOf(it.urlTemplate) + it.regionalTemplates.values }.forEach { template ->
            assertTrue(template, template.startsWith("https://"))
            forbidden.forEach { assertFalse("$template carries $it", template.contains(it, ignoreCase = true)) }
        }
    }

    @Test
    fun `ids are unique`() {
        val ids = GiftSearchSites.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun `Google Shopping uses the German host for German and dot-com otherwise`() {
        assertTrue(site("google_shopping", german).urlFor("x").startsWith("https://www.google.de/"))
        assertTrue(site("google_shopping", english).urlFor("x").startsWith("https://www.google.com/"))
        assertTrue(site("google_shopping", Locale.FRENCH).urlFor("x").startsWith("https://www.google.com/"))
    }

    @Test
    fun `an unknown id answers nothing`() {
        assertNull(GiftSearchSites.byId("altavista", german))
    }

    // ── Defaults and the setting ────────────────────────────────────────────────────

    @Test
    fun `a German install defaults to the German comparison sites`() {
        assertEquals(
            setOf("idealo", "geizhals", "billiger", "mydealz", "amazon_de", "google_shopping"),
            defaultGiftSites(german),
        )
        assertEquals(defaultGiftSites(german), defaultGiftSites(Locale.GERMANY))
    }

    @Test
    fun `every other language defaults to the UK sites`() {
        val expected = setOf("idealo_uk", "skinflint", "hotukdeals", "amazon_uk", "google_shopping")
        assertEquals(expected, defaultGiftSites(english))
        assertEquals(expected, defaultGiftSites(Locale.FRENCH))
    }

    @Test
    fun `every default names a site the catalog has`() {
        val ids = GiftSearchSites.all.map { it.id }.toSet()
        assertTrue(ids.containsAll(defaultGiftSites(german)))
        assertTrue(ids.containsAll(defaultGiftSites(english)))
    }

    @Test
    fun `no selection means the defaults, in catalog order`() {
        val enabled = GiftSearchSites.enabled(null, german).map { it.id }
        assertEquals(listOf("idealo", "geizhals", "billiger", "mydealz", "amazon_de", "google_shopping"), enabled)
    }

    @Test
    fun `a selection is honoured as it is, unknown ids skipped, empty meaning none`() {
        assertEquals(listOf("check24", "ebay_de"), GiftSearchSites.enabled(setOf("ebay_de", "check24", "gone"), german).map { it.id })
        assertTrue(GiftSearchSites.enabled(emptySet(), german).isEmpty())
    }

    @Test
    fun `the first toggle starts from the defaults`() {
        val after = toggledGiftSites(null, "check24", german)
        assertEquals(defaultGiftSites(german) + "check24", after)
        assertEquals(defaultGiftSites(german) - "idealo", toggledGiftSites(null, "idealo", german))
        assertEquals(setOf("idealo"), toggledGiftSites(emptySet(), "idealo", german))
    }

    @Test
    fun `the catalog lists the language's own sites first`() {
        val catalog = GiftSearchSites.catalog(english)
        assertEquals(GiftSearchSites.all.size, catalog.size)
        val firstForeign = catalog.indexOfFirst { "en" !in it.locales }
        assertTrue(catalog.drop(firstForeign).none { "en" in it.locales })
    }

    // ── The query ───────────────────────────────────────────────────────────────────

    private val de = QuickAddLexicon.forLocale(german)
    private val en = QuickAddLexicon.forLocale(english)

    @Test
    fun `a trailing recipient is stripped`() {
        assertEquals("Lego Technic", giftSearchQuery("Lego Technic für Max", de))
        assertEquals("Lego Technic", giftSearchQuery("Lego Technic for Max", en))
    }

    @Test
    fun `a two-word recipient is stripped too`() {
        assertEquals("Buch", giftSearchQuery("Buch für Tante Erna", de))
    }

    @Test
    fun `the German lexicon folds English in, the English one does not know für`() {
        assertEquals("Puzzle", giftSearchQuery("Puzzle for Anna", de))
        assertEquals("Puzzle für Anna", giftSearchQuery("Puzzle für Anna", en))
    }

    @Test
    fun `the keyword is matched in any case and spelled without umlaut`() {
        assertEquals("Schal", giftSearchQuery("Schal Für Oma", de))
        assertEquals("Schal", giftSearchQuery("Schal fuer Oma", de))
    }

    @Test
    fun `a lower-case word after for is not a name`() {
        assertEquals("Case for iPhone 15", giftSearchQuery("Case for iPhone 15", en))
        assertEquals("Stand for laptop", giftSearchQuery("Stand for laptop", en))
    }

    @Test
    fun `only the end of the title counts`() {
        assertEquals("Gutschein für Kino zu zweit", giftSearchQuery("Gutschein für Kino zu zweit", de))
    }

    @Test
    fun `whitespace and a trailing comma are tidied`() {
        assertEquals("Lego Technic", giftSearchQuery("  Lego   Technic,  für Max ", de))
    }

    @Test
    fun `a title that would be left empty is searched whole`() {
        assertEquals("für Max", giftSearchQuery("für Max", de))
        assertEquals("Kopfhörer", giftSearchQuery("Kopfhörer", de))
        assertEquals("", giftSearchQuery("   ", de))
    }
}
