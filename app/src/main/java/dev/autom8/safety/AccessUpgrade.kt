package dev.autom8.safety

import dev.autom8.Autom8App
import dev.autom8.data.UserAddons
import dev.autom8.ui.requiredGrants
import dev.autom8.ui.uses

/**
 * Some functions that needed no access now need one (the clipboard, running other automations, files, personal
 * details, heart rate and steps). Once, after the update that brought this, whatever was already switched on or had
 * been given access keeps working: it is given the new access its code uses. Anything added later asks as usual.
 */
object AccessUpgrade {
    private const val DONE = "upgrade.access2"
    private val ADDED = setOf("clipboard", "runAutomations", "files", "personal")

    fun run(app: Autom8App) {
        val db = app.db
        if (db.get("settings", DONE) == true) return
        runCatching {
            val registry = app.registry
            val ofAddonsOn = UserAddons.all(db).filter { it.on }.flatMap { a -> listOf(a.library) + a.automations + UserAddons.runnerIds(db, a) }.toSet()
            db.automations().forEach { x ->
                if (!x.enabled && x.grants.isEmpty() && x.id !in ofAddonsOn) return@forEach
                val more = requiredGrants(registry, x.source, x.trigger).intersect(ADDED) +
                    (if (uses(x.source, "watch.heartRate") || uses(x.source, "steps.today")) setOf("health") else emptySet()) +
                    // The screen agent could copy text and run automations when the model chose to.
                    (if (Regex("agent\\.(run|decide)\\s*\\(").containsMatchIn(x.source)) setOf("clipboard", "runAutomations") else emptySet())
                if (!x.grants.containsAll(more)) db.save(x.copy(grants = x.grants + more))
            }
        }.onSuccess { db.set("settings", DONE, true) }
    }
}
