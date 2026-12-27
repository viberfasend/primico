package de.andi1984.cadence.ui.projects

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.andi1984.cadence.ui.resources.Res
import de.andi1984.cadence.ui.resources.*
import de.andi1984.cadence.domain.model.Project
import de.andi1984.cadence.domain.model.ProjectKind
import de.andi1984.cadence.domain.model.Section
import de.andi1984.cadence.ui.CadenceUiState
import de.andi1984.cadence.ui.components.AppIcons
import de.andi1984.cadence.ui.components.CadenceChip
import de.andi1984.cadence.ui.components.LabelTooltip
import de.andi1984.cadence.ui.components.parseColor

@Composable
fun ProjectMenu(
    project: Project,
    canAddSubproject: Boolean,
    onEdit: () -> Unit,
    onAddSubproject: () -> Unit,
    onDelete: () -> Unit,
    onAddSection: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        LabelTooltip(stringResource(Res.string.projects_actions, project.name)) {
            IconButton(onClick = { open = true }) {
                Icon(
                    imageVector = AppIcons.MoreVert,
                    contentDescription = stringResource(Res.string.projects_actions, project.name),
                )
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.projects_edit)) },
                onClick = {
                    open = false
                    onEdit()
                },
                leadingIcon = { Icon(AppIcons.Edit, contentDescription = null) },
            )
            if (canAddSubproject) {
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.projects_new_subproject)) },
                    onClick = {
                        open = false
                        onAddSubproject()
                    },
                    leadingIcon = { Icon(AppIcons.CreateNewFolder, contentDescription = null) },
                )
            }
            // Only where the project's own list is on screen: adding a band to a list you are not
            // looking at would put the heading somewhere the user cannot see it land.
            if (onAddSection != null) {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(
                                when {
                                    project.isGiftList -> Res.string.gift_sections_new
                                    project.isShoppingList -> Res.string.shopping_sections_new
                                    else -> Res.string.sections_new
                                },
                            ),
                        )
                    },
                    onClick = {
                        open = false
                        onAddSection()
                    },
                    leadingIcon = {
                        Icon(
                            when {
                                project.isGiftList -> AppIcons.Person
                                project.isShoppingList -> AppIcons.Section
                                else -> AppIcons.Section
                            },
                            contentDescription = null,
                        )
                    },
                )
            }
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(Res.string.projects_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                },
                onClick = {
                    open = false
                    onDelete()
                },
                leadingIcon = {
                    Icon(
                        imageVector = AppIcons.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                },
            )
        }
    }
}

/**
 * The palette a project can be tinted with; the label is what a screen reader announces.
 *
 * Tags share it (`ui/tags/TagDialogs.kt`) rather than declaring six colours of their own: two
 * palettes drift, and a tag is told apart from a project by the `@` on its chip, never by which
 * colours it may wear.
 */
val PROJECT_COLORS = listOf(
    "#006A60" to Res.string.projects_color_teal,
    "#3E6373" to Res.string.projects_color_slate,
    "#A1560A" to Res.string.projects_color_amber,
    "#7D5260" to Res.string.projects_color_plum,
    "#6F7976" to Res.string.projects_color_sage,
    "#BA1A1A" to Res.string.projects_color_red,
)

/**
 * Creates or edits a project — the same dialog either way, because the fields are the same and
 * only the title and the confirm button change.
 *
 * [candidates] are the projects this one may be nested under. It is empty when nesting is not on
 * offer at all (a project with subprojects of its own cannot become one), and the section is then
 * left out rather than shown disabled.
 *
 * The kind picker (ADRs 0010 and 0012) sits under the name: Standard, Gift list or Shopping list,
 * with a line saying what the choice means. A new project starts as Standard whatever its parent
 * is — a subproject has a kind of its own.
 */
@OptIn(ExperimentalLayoutApi::class)
