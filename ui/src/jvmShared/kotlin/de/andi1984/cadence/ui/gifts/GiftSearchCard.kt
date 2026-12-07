package de.andi1984.cadence.ui.gifts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.andi1984.cadence.ui.components.AppIcons
import de.andi1984.cadence.ui.components.CadenceChip
import de.andi1984.cadence.ui.format.currentLocale
import de.andi1984.cadence.ui.resources.Res
import de.andi1984.cadence.ui.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * "Find online" on a gift-list task (#263): what will be searched for, a chip per site switched
 * on in Settings, and the privacy promise in plain words.
 *
 * The task detail screen draws it after the attachments card, and only where
 * `CadenceUiState.isGiftList` says so. [query] is shown before anything is opened because the
 * recipient-stripping is a guess (`giftSearchQuery`), and a guess the user can see is one they can
 * fix by editing the title. Nothing here touches the network: a chip calls [onOpen], which hands
 * a plain search URL to the browser.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GiftSearchCard(
    query: String,
    sites: List<GiftSearchSite>,
    onOpen: (GiftSearchSite) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val price = sites.filter { it.group == GiftSearchGroup.PRICE }
    val dealsAndShops = sites.filter { it.group != GiftSearchGroup.PRICE }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(scheme.surfaceContainer)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = AppIcons.Storefront,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = stringResource(Res.string.gift_find_online),
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
            )
        }
        Text(
            text = stringResource(Res.string.gift_find_online_query, query),
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        if (sites.isEmpty()) {
            Text(
                text = stringResource(Res.string.gift_no_sites),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        } else {
            SiteGroup(Res.string.gift_group_price, price, onOpen)
            SiteGroup(Res.string.gift_group_deals_shops, dealsAndShops, onOpen)
        }

        Text(
            text = stringResource(Res.string.gift_privacy_note),
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SiteGroup(
    title: StringResource,
    sites: List<GiftSearchSite>,
    onOpen: (GiftSearchSite) -> Unit,
) {
    if (sites.isEmpty()) return
    Text(
        // The design's small caps label; upper-cased for the app language, not the system's.
        text = stringResource(title).uppercase(currentLocale()),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 4.dp),
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        sites.forEach { site ->
            val spoken = stringResource(Res.string.gift_open_site, site.name)
            CadenceChip(
                label = site.name,
                selected = false,
                onClick = { onOpen(site) },
                leadingIcon = AppIcons.OpenInNew,
                // A bare "idealo" does not say a tap leaves the app; the spoken label does.
                modifier = Modifier.semantics { contentDescription = spoken },
            )
        }
    }
}
