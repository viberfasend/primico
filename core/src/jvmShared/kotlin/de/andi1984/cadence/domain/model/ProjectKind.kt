package de.andi1984.cadence.domain.model

/**
 * What a project is for (#261, ADR 0010).
 *
 * [GIFTS] marks a gift list: every task is a gift idea, sections stand for the people they are
 * for, and each task offers "Find online" — plain search links to price-comparison and deal
 * sites, opened in the browser. [SHOPPING] marks a shopping list whose sections flex between
 * categories and stores and whose tasks offer article-search links (ADR 0012). Stored, synced and
 * backed up by its [name]; anything a reader does not recognise decodes to [STANDARD] via
 * [fromName], so a newer kind never breaks an older install.
 */
enum class ProjectKind {
    STANDARD,
    GIFTS,
    SHOPPING;

    companion object {
        fun fromName(name: String?): ProjectKind =
            entries.firstOrNull { it.name == name } ?: STANDARD
    }
}
