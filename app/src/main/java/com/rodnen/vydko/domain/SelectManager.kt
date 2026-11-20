package com.rodnen.vydko.domain

import com.rodnen.vydko.config.Constants
import com.rodnen.vydko.config.DsoOption
import com.rodnen.vydko.config.Provider
import com.rodnen.vydko.data.local.AppCache
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class Selection(
    val provider: Provider,
    val dso: DsoOption,
    val group: String
) {
    val dsoId get() = dso.value
    val regionId get() = dso.region
    val isValid get() = !Constants.isInvalid(group, regionId, dsoId)
}

/** Порт SelectManager: вибір ОСР і черги окремо для кожного постачальника. */
class SelectManager(private val cache: AppCache) {
    private val _state = MutableStateFlow(load(cache.activeProvider))
    val state: StateFlow<Selection> = _state

    fun options(provider: Provider) = Constants.DSO_OPTIONS.getValue(provider)

    fun queueOptions(region: String): List<String> {
        val pattern = Constants.QUEUE_PATTERNS[region] ?: return listOf(Constants.DEFAULT_QUEUE)
        val (groups, subs) = pattern
        return listOf(Constants.DEFAULT_QUEUE) +
            (1..groups).flatMap { g -> (1..subs).map { s -> "$g.$s" } }
    }

    private fun load(provider: Provider): Selection {
        val saved = cache.getSelect(provider)
        val dso = options(provider).firstOrNull { it.value == saved.dsoId } ?: options(provider).first()
        val group = saved.group?.takeIf { it in queueOptions(dso.region) } ?: Constants.DEFAULT_QUEUE
        return Selection(provider, dso, group)
    }

    /** Перечитує стан після завантаження кешу. */
    fun reload() { _state.value = load(cache.activeProvider) }

    fun setProvider(provider: Provider) { _state.value = load(provider) }

    fun setDso(option: DsoOption) {
        val cur = _state.value
        val regionChanged = option.region != cur.regionId
        val group = if (regionChanged) Constants.DEFAULT_QUEUE else cur.group
        cache.updateSelect(cur.provider) {
            dsoId = option.value; regionId = option.region; this.group = group
        }
        _state.value = cur.copy(dso = option, group = group)
    }

    fun setGroup(group: String) {
        val cur = _state.value
        cache.updateSelect(cur.provider) { this.group = group }
        _state.value = cur.copy(group = group)
    }
}
