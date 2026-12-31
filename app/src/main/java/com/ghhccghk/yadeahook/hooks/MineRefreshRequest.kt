package com.ghhccghk.yadeahook.hooks

/** A queued refresh belongs to one setting/configuration generation and system mode. */
internal data class MineRefreshRequest(val generation: Int, val night: Boolean) {
    fun currentMode(currentGeneration: Int, activeMode: Boolean?): Boolean? =
        activeMode?.takeIf { currentGeneration == generation && it == night }
}

internal enum class MineRefreshPath { Flutter, TabBar }
internal enum class MineRefreshOutcome { Skipped, Failed, Dispatched }

/** One attempt per route and refresh key. A failed Flutter send must not block the tab bar. */
internal class MineRefreshDelivery {
    private val outcomes = mutableMapOf<MineRefreshPath, MineRefreshOutcome>()
    val dispatched: Boolean get() = MineRefreshOutcome.Dispatched in outcomes.values

    fun dispatch(
        stillCurrent: () -> Boolean,
        flutter: (() -> Boolean)?,
        tabBar: (() -> Boolean)?,
        report: (MineRefreshPath, MineRefreshOutcome, Throwable?) -> Unit,
    ) {
        fun attempt(path: MineRefreshPath, action: (() -> Boolean)?) {
            if (path in outcomes || !stillCurrent()) return
            outcomes[path] = MineRefreshOutcome.Skipped
            var error: Throwable? = null
            val outcome = try {
                if (action?.invoke() == true) MineRefreshOutcome.Dispatched else MineRefreshOutcome.Skipped
            } catch (cause: Exception) {
                error = cause
                MineRefreshOutcome.Failed
            } catch (cause: LinkageError) {
                error = cause
                MineRefreshOutcome.Failed
            }
            outcomes[path] = outcome
            report(path, outcome, error)
        }
        attempt(MineRefreshPath.Flutter, flutter)
        attempt(MineRefreshPath.TabBar, tabBar)
    }
}

internal enum class MainTab { Other, Mine, Unknown }

// An unverifiable MainActivity tab must not accidentally reload Mine.
internal fun MainTab?.allowsMainRecreation(): Boolean = this == MainTab.Other
