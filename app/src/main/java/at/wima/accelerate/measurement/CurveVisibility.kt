package at.wima.accelerate.measurement

/**
 * Rule "at least one curve visible" per view (Story 58, addendum 2). Pure Kotlin.
 * Only views with curves (Default, Hanteltraining) are concerned; "Rohwerte" has none.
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

    /** Result of [repair]: [visible] with every view showing at least one curve; [repairedViews] got [firstStart]. */
    class Repaired(val visible: Set<Curve>, val repairedViews: List<View>)

    /** A view without any visible curve gets the curves of [firstStart] that belong to it. */
    fun repair(visible: Set<Curve>, firstStart: Set<Curve>): Repaired {
        var result = visible
        val repaired = mutableListOf<View>()
        for (view in View.entries) {
            val curves = view.curves
            if (curves.isEmpty() || curves.any { it in visible }) continue
            result = result + firstStart.filter { it.view == view }
            repaired += view
        }
        return Repaired(result, repaired)
    }
}
