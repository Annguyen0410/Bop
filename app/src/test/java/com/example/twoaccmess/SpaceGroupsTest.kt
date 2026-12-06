package com.example.twoaccmess

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The automatic app list rule: one app with more than two spaces folds into a single named list in the
 * spaces page and in the floating bubble's menu, and tapping the list expands its spaces again. The
 * grouping is derived from the app name alone and is never persisted.
 */
class SpaceGroupsTest {
    private fun space(id: AccountId, appId: String, label: String = "Account ${id.name}") =
        AccountBinding(id, label, appId = appId)

    private fun threeMessengers() = listOf(
        space(AccountId.A, "messenger", "Work"),
        space(AccountId.B, "facebook"),
        space(AccountId.C, "messenger", "Side"),
        space(AccountId.D, "messenger", "Fan"),
        space(AccountId.E, "telegram"),
    )

    @Test fun more_than_two_spaces_of_one_app_fold_into_one_named_list() {
        val entries = SpaceGroups.plan(threeMessengers())
        assertEquals(3, entries.size)
        val group = entries.filterIsInstance<SpaceGroups.Group>().single()
        assertEquals("messenger", group.appId)
        assertEquals("Messenger", group.label)
        assertEquals(listOf("Work", "Side", "Fan"), group.members.map { it.label })
        assertEquals(2, entries.filterIsInstance<SpaceGroups.Single>().size)
    }

    @Test fun two_spaces_of_one_app_stay_two_ordinary_cards() {
        val entries = SpaceGroups.plan(listOf(space(AccountId.A, "messenger"), space(AccountId.B, "messenger")))
        assertEquals(2, entries.size)
        assertTrue("a list of two would hide as much as it tidied", entries.all { it is SpaceGroups.Single })
    }

    @Test fun a_list_sits_where_its_first_space_sat_and_other_cards_keep_their_place() {
        val entries = SpaceGroups.plan(threeMessengers())
        assertEquals("messenger", entries[0].appId)
        assertEquals("facebook", entries[1].appId)
        assertEquals("telegram", entries[2].appId)
    }

    @Test fun every_app_gets_its_own_list_and_lone_apps_never_join_one() {
        val entries = SpaceGroups.plan(threeMessengers() + listOf(
            space(AccountId.F, "telegram", "TG 1"),
            space(AccountId.G, "telegram", "TG 2"),
            space(AccountId.H, "telegram", "TG 3"),
        ))
        val groups = entries.filterIsInstance<SpaceGroups.Group>()
        assertEquals(listOf("messenger", "telegram"), groups.map { it.appId })
        assertEquals("telegram folds all four of its spaces, not three of them",
            listOf(3, 4), groups.map { it.members.size })
        assertEquals("facebook stays a lone card", listOf("Account B"),
            entries.filterIsInstance<SpaceGroups.Single>().map { it.account.label })
    }

    @Test fun a_list_never_mixes_spaces_of_different_apps() {
        SpaceGroups.plan(threeMessengers()).filterIsInstance<SpaceGroups.Group>().forEach { group ->
            assertTrue(group.members.all { it.appId == group.appId })
        }
    }

    @Test fun a_collapsed_list_is_one_line_and_an_expanded_one_shows_its_spaces() {
        val entries = SpaceGroups.plan(threeMessengers())
        val collapsed = SpaceGroups.rows(entries)
        assertEquals(2, collapsed.size)
        assertEquals("one header plus the two lone cards", listOf(1, 2),
            collapsed.map { if (it is SpaceGroups.Line.Header) 1 else (it as SpaceGroups.Line.Cards).accounts.size })

        val expanded = SpaceGroups.rows(entries, expanded = setOf("messenger"))
        assertEquals("the header stays at the top of its list",
            "messenger", (expanded[0] as SpaceGroups.Line.Header).group.appId)
        assertEquals(listOf("Work", "Side", "Fan"), expanded.drop(1).take(2)
            .flatMap { (it as SpaceGroups.Line.Cards).accounts }.map { it.label })
    }

    @Test fun searching_expands_every_list_so_a_match_never_stays_hidden() {
        val lines = SpaceGroups.rows(SpaceGroups.plan(threeMessengers()), expandAll = true)
        assertEquals(4, lines.size)
    }

    @Test fun cards_rows_keep_the_two_column_grid_of_the_page() {
        val lines = SpaceGroups.rows(SpaceGroups.plan(threeMessengers()), expandAll = true)
        val cards = lines.filterIsInstance<SpaceGroups.Line.Cards>()
        assertEquals(listOf(2, 1, 2), cards.map { it.accounts.size })
    }
}
