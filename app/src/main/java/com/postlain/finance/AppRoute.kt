package com.postlain.finance

/**
 * Type-safe route hierarchy replacing overlapping integer tab ranges.
 * Eliminates the tab=25 ("Chúng ta") double-highlight and root Back button bugs.
 */
sealed interface AppRoute {
    val isRoot: Boolean get() = false
    val legacyTab: Int

    data object Today : AppRoute { override val isRoot = true; override val legacyTab = 0 }
    data class Money(val section: Int = 0) : AppRoute {
        override val isRoot = true
        override val legacyTab = when (section) {
            1 -> 1; 2 -> 3; 3 -> 5; 4 -> 8; else -> 19
        }
    }
    data object LifeHub : AppRoute { override val isRoot = true; override val legacyTab = 4 }
    data object Us : AppRoute { override val isRoot = true; override val legacyTab = 25 }

    data class LifeDomain(val domainKey: String) : AppRoute {
        override val legacyTab = lifeTarget(domainKey)
    }
    data object Ledger : AppRoute { override val legacyTab = 1 }
    data object QuickEntry : AppRoute { override val legacyTab = 2 }
    data object Allocation : AppRoute { override val legacyTab = 3 }
    data class Assets(val initial: Int = 0) : AppRoute { override val legacyTab = 10 + initial.coerceIn(0, 7) }
    data object Reports : AppRoute { override val legacyTab = 7 }
    data object Outlook : AppRoute { override val legacyTab = 8 }
    data object Calculator : AppRoute { override val legacyTab = 9 }
    data object FamilyLegacy : AppRoute { override val legacyTab = 18 }
    data object Settings : AppRoute { override val legacyTab = 6 }
    data object Reminders : AppRoute { override val legacyTab = 32 }
    data object Trash : AppRoute { override val legacyTab = 33 }
    data object Notifications : AppRoute { override val legacyTab = 34 }

    companion object {
        fun fromLegacyTab(tab: Int): AppRoute = when (tab) {
            0, 30 -> Today
            1 -> Ledger
            2 -> QuickEntry
            3 -> Allocation
            4 -> LifeHub
            5 -> Assets(0)
            6 -> Settings
            7 -> Reports
            8 -> Outlook
            9 -> Calculator
            in 10..17 -> Assets(tab - 10)
            18 -> FamilyLegacy
            19 -> Money(0)
            25 -> Us
            32 -> Reminders
            33 -> Trash
            34 -> Notifications
            else -> spaces.firstOrNull { it.tab == tab }?.let { LifeDomain(it.key) } ?: Today
        }
    }
}
