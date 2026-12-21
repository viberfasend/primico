package de.andi1984.cadence.ui.shopping

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShoppingSearchSitesTest {

    private fun site(id: String) = ShoppingSearchSites.byId(id)!!

    @Test
    fun `shop queries are UTF-8 percent-encoded with percent-20 spaces`() {
        assertEquals(
            "https://shop.rewe.de/productList?search=Kaffee%20%26%20Tee",
            site("rewe").urlFor(" Kaffee & Tee "),
        )
        assertEquals("M%C3%BCsli", encodeShoppingQuery("Müsli"))
        assertEquals("Disney%2B%20Abo", encodeShoppingQuery("Disney+ Abo"))
        assertEquals("C%23%20Buch", encodeShoppingQuery("C# Buch"))
    }

    @Test
    fun `kaufda searches its offers with the same query encoding`() {
        assertEquals(
            "https://www.kaufda.de/search?query=K%C3%A4se%20gerieben",
            site("kaufda").urlFor("Käse gerieben"),
        )
    }

    @Test
    fun `kaufland searches the filiale search page with the same query encoding`() {
        assertEquals(
            "https://filiale.kaufland.de/suche.html?q=K%C3%A4se%20gerieben",
            site("kaufland").urlFor("Käse gerieben"),
        )
    }

    @Test
    fun `a leading quantity is left out of the query`() {
        assertEquals("Milch", shoppingSearchQuery("2x Milch"))
        assertEquals("Milch", shoppingSearchQuery("2 x Milch"))
        assertEquals("Mehl", shoppingSearchQuery("500 g Mehl"))
        assertEquals("Mehl", shoppingSearchQuery("500g Mehl"))
        assertEquals("Vollmilch", shoppingSearchQuery("1,5 l Vollmilch"))
        assertEquals("Butter", shoppingSearchQuery("2 Pck. Butter"))
        assertEquals("Äpfel", shoppingSearchQuery("3 Äpfel"))
        assertEquals("Lauch", shoppingSearchQuery("2 Lauch"))
        assertEquals("Xylit", shoppingSearchQuery("1 Xylit"))
        assertEquals("eggs", shoppingSearchQuery("6 eggs"))
    }

    @Test
    fun `a number that names the product stays, and nothing is searched for empty`() {
        assertEquals("Vollmilch 1,5 %", shoppingSearchQuery("Vollmilch 1,5 %"))
        assertEquals("Kaffee Gemahlen", shoppingSearchQuery("  Kaffee   Gemahlen "))
        assertEquals("3", shoppingSearchQuery("3"))
    }

    @Test
    fun `every template carries the placeholder exactly once`() {
        ShoppingSearchSites.all.forEach { site ->
            assertEquals(site.urlTemplate, 1, site.urlTemplate.windowed(SHOPPING_QUERY_PLACEHOLDER.length).count { it == SHOPPING_QUERY_PLACEHOLDER })
        }
    }

    @Test
    fun `every template is plain https without affiliate or tracking parameters`() {
        val forbidden = listOf("tag=", "affiliate", "aff_", "ref=", "utm_", "campid", "partner")
        ShoppingSearchSites.all.forEach { site ->
            assertTrue(site.urlTemplate, site.urlTemplate.startsWith("https://"))
            forbidden.forEach { assertFalse("${site.urlTemplate} carries $it", site.urlTemplate.contains(it, ignoreCase = true)) }
        }
    }

    @Test
    fun `ids are unique and unknown ids answer nothing`() {
        val ids = ShoppingSearchSites.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertNull(ShoppingSearchSites.byId("unknown"))
    }

    @Test
    fun `the catalog separates offer pages from online shops`() {
        assertEquals(listOf("kaufda"), ShoppingSearchSites.all.filter { it.group == ShoppingSearchGroup.OFFERS }.map { it.id })
        assertEquals(
            listOf("rewe", "kaufland", "lidl", "dm", "rossmann"),
            ShoppingSearchSites.all.filter { it.group == ShoppingSearchGroup.SHOPS }.map { it.id },
        )
    }
}
