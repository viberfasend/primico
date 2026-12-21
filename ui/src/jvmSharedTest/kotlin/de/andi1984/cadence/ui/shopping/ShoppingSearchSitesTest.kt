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
    fun `kaufda queries become normalized path slugs`() {
        assertEquals(
            "https://www.kaufda.de/Angebote/Kaffee-Gemahlen",
            site("kaufda").urlFor(" Kaffee   Gemahlen "),
        )
        assertEquals("Muesli", kaufdaPathQuery("Müsli"))
        assertEquals("Kaffee-Tee", kaufdaPathQuery("Kaffee & Tee"))
        assertEquals("Suesses-Weiss", kaufdaPathQuery("Süßes Weiß"))
        assertEquals("C-Buch", kaufdaPathQuery("C# Buch"))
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
