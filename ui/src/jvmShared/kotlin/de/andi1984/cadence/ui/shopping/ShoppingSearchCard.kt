package de.andi1984.cadence.ui.shopping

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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShoppingSearchCard(
    query: String,
    onOpen: (ShoppingSearchSite) -> Unit,
    sites: List<ShoppingSearchSite> = ShoppingSearchSites.all,
) {
    val scheme = MaterialTheme.colorScheme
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
                text = stringResource(Res.string.shopping_find_online),
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
            )
        }
        Text(
            text = stringResource(Res.string.shopping_find_online_query, query),
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        ShoppingSiteGroup(
            title = Res.string.shopping_group_offers,
            sites = sites.filter { it.group == ShoppingSearchGroup.OFFERS },
            onOpen = onOpen,
        )
        ShoppingSiteGroup(
            title = Res.string.shopping_group_shops,
            sites = sites.filter { it.group == ShoppingSearchGroup.SHOPS },
            onOpen = onOpen,
        )
        Text(
            text = stringResource(Res.string.shopping_privacy_note),
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShoppingSiteGroup(
    title: StringResource,
    sites: List<ShoppingSearchSite>,
    onOpen: (ShoppingSearchSite) -> Unit,
) {
    if (sites.isEmpty()) return
    Text(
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
            val spoken = stringResource(Res.string.shopping_open_site, site.name)
            CadenceChip(
                label = site.name,
                selected = false,
                onClick = { onOpen(site) },
                leadingIcon = AppIcons.OpenInNew,
                modifier = Modifier.semantics { contentDescription = spoken },
            )
        }
    }
}
