package com.example.twoaccmess

/**
 * Automatic app lists: when one app owns more than two spaces, they fold into a single named list.
 *
 * The complaint this answers: past a handful of spaces the grid stops being scannable and the user
 * cannot drag cards around to tidy it. So the tidy-up is not manual at all — it is derived from the
 * one fact every space already carries, its app ([AccountBinding.appId]). Messenger with three spaces
 * becomes one "Messenger" list; the list shows in the spaces page and in the floating bubble's menu,
 * and tapping it expands its spaces again. Two spaces of one app stay two ordinary cards: a list of
 * two would hide as much as it tidied.
 *
 * Everything here is pure so both surfaces (Compose page, overlay menu) render the same grouping and
 * the rule can be unit-tested without a device. Nothing is persisted: the moment an app drops below
 * [GROUP_MIN] spaces the list simply stops existing.
 */
object SpaceGroups {
    /** "More than two spaces" is the fold rule — three of one app make a list, two do not. */
    const val GROUP_MIN = 3

    /** One entry of the tidy layout: a lone space, or one app's list. */
    sealed interface Entry {
        val members: List<AccountBinding>
        val appId: String
        val label: String
    }

    data class Single(val account: AccountBinding) : Entry {
        override val members get() = listOf(account)
        override val appId get() = account.appId
        override val label get() = account.app.label
    }

    /** One app's spaces folded together. Named after the app, never after one of its accounts. */
    data class Group(
        override val appId: String,
        override val label: String,
        val accent: Int,
        override val members: List<AccountBinding>,
    ) : Entry {
        init { require(members.size >= GROUP_MIN && members.all { it.appId == appId }) }
    }

    /**
     * Folds [accounts] into entries, keeping the original order wherever possible: a list sits where
     * its first space sat, and apps below the fold rule keep every card exactly where it was.
     */
    fun plan(accounts: List<AccountBinding>): List<Entry> {
        val folded = accounts.groupBy { it.appId }.filterValues { it.size >= GROUP_MIN }.keys
        val emitted = mutableSetOf<String>()
        return accounts.mapNotNull { account ->
            when {
                account.appId !in folded -> Single(account)
                emitted.add(account.appId) -> Group(account.appId, account.app.label, account.app.accent,
                    accounts.filter { it.appId == account.appId })
                else -> null
            }
        }
    }

    /** One rendered line: a row of one or two cards, or the header of a (possibly expanded) list. */
    sealed interface Line {
        data class Cards(val accounts: List<AccountBinding>) : Line
        data class Header(val group: Group) : Line
    }

    /**
     * Turns entries into render lines. A list is one header while collapsed and the header plus its
     * spaces (two cards per row, the page's grid) while expanded. [expandAll] is the search/filter
     * case: a match must never stay hidden inside a folded list.
     */
    fun rows(entries: List<Entry>, expanded: Set<String> = emptySet(), expandAll: Boolean = false): List<Line> {
        val lines = mutableListOf<Line>()
        val singles = mutableListOf<AccountBinding>()
        fun flush() {
            singles.chunked(2).forEach { lines += Line.Cards(it) }
            singles.clear()
        }
        entries.forEach { entry ->
            when (entry) {
                is Single -> singles += entry.account
                is Group -> {
                    flush()
                    lines += Line.Header(entry)
                    if (expandAll || entry.appId in expanded) {
                        entry.members.chunked(2).forEach { lines += Line.Cards(it) }
                    }
                }
            }
        }
        flush()
        return lines
    }
}
