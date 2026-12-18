package at.wima.accelerate.measurement

/**
 * Rule "at least one curve visible" per view (Story 58, addendum 2). Pure Kotlin.
 * Only views with curves (Default, Hanteltraining) are concerned; "Rohwerte" has none. Hanteltraining shows exactly
 * one curve ([View.exclusiveCurves], [select], Story 72).
 */
object CurveVisibility {

    sealed class Toggle {
        /** The toggle is applied: new set of visible curves. */
        class Changed(val visible: Set<Curve>) : Toggle()

        /** Refused: [Toggle] would switch off the last visible curve of its view. */
        object LastVisible : Toggle()
    }

    /** Switches [curve] on or off; the last visible curve of its view cannot be switched off. */
    fun toggle(visible: Set<Curve>, curve: Curve): Toggle {
        if (curve !in visible) return Toggle.Changed(visible + curve)
        val othersOfView = curve.view.curves.filter { it != curve && it in visible }
        if (othersOfView.isEmpty()) return Toggle.LastVisible
        return Toggle.Changed(visible - curve)
    }

    sealed class Select {
        /** [curve] is now the only visible curve of its view. */
        class Changed(val visible: Set<Curve>) : Select()

        /** [curve] was already the selected one: nothing changes. */
        object AlreadySelected : Select()
    }

    /** Story 72: in a view with [View.exclusiveCurves], [curve] becomes its only visible curve. */
    fun select(visible: Set<Curve>, curve: Curve): Select {
        val ofView = curve.view.curves
        if (curve in visible && ofView.none { it != curve && it in visible }) return Select.AlreadySelected
        return Select.Changed(visible - ofView.toSet() + curve)
    }

    /**
     * Result of [repair]: [visible] with every view showing at least one curve; [repairedViews] got [firstStart];
     * [narrowedViews] are exclusive views that had more than one visible curve (Story 72).
     */
    class Repaired(val visible: Set<Curve>, val repairedViews: List<View>, val narrowedViews: List<View> = emptyList())

    /**
     * A view without any visible curve gets the curves of [firstStart] that belong to it. Story 72: an exclusive view
     * with more than one visible curve keeps only the first of them in the order of [Curve].
     */
    fun repair(visible: Set<Curve>, firstStart: Set<Curve>): Repaired {
        var result = visible
        val repaired = mutableListOf<View>()
        for (view in View.entries) {
            val curves = view.curves
            if (curves.isEmpty() || curves.any { it in visible }) continue
            result = result + firstStart.filter { it.view == view }
            repaired += view
        }
        val narrowed = mutableListOf<View>()
        for (view in View.entries) {
            if (!view.exclusiveCurves) continue
            val shown = view.curves.filter { it in result }
            if (shown.size <= 1) continue
            result = result - shown.drop(1).toSet()
            narrowed += view
        }
        return Repaired(result, repaired, narrowed)
    }
}
