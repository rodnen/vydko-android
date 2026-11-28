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
    private val _groups = MutableStateFlow<List<String>>(emptyList())

    /** Актуальні групи поточного ОСР (без пункту «Усі»). */
    val groups: StateFlow<List<String>> = _groups

    private val _state = MutableStateFlow(load(cache.activeProvider))
    val state: StateFlow<Selection> = _state

    fun options(provider: Provider) = Constants.DSO_OPTIONS.getValue(provider)

    fun queueOptions(current: String): List<String> = buildList {
        add(Constants.DEFAULT_QUEUE)
        addAll(_groups.value)
        if (current != Constants.DEFAULT_QUEUE && current !in _groups.value) add(current)
    }

    private fun load(provider: Provider): Selection {
        val saved = cache.getSelect(provider)
        val dso = options(provider).firstOrNull { it.value == saved.dsoId } ?: options(provider).first()
        val groups = cache.getGroups(Constants.dtekTypeOf(dso.value))
        _groups.value = groups
        // Поки список груп невідомий, довіряємо збереженій групі: актуальний список
        // прийде разом із розкладом і за потреби виправить її (див. updateGroups).
        val group = saved.group
            ?.takeIf { dso.value != Constants.NONE && (groups.isEmpty() || it in groups) }
            ?: Constants.DEFAULT_QUEUE
        return Selection(provider, dso, group)
    }

    /** Перечитує стан після завантаження кешу. */
    fun reload() {
        _state.value = load(cache.activeProvider)
    }

    fun setProvider(provider: Provider) {
        _state.value = load(provider)
    }

    fun setDso(option: DsoOption) {
        val cur = _state.value
        // Групи залежать від ОСР (301 і 303 мають однаковий регіон, але різні групи),
        // тому при зміні ОСР група скидається на «Усі».
        val group = if (option.value != cur.dsoId) Constants.DEFAULT_QUEUE else cur.group
        cache.updateSelect(cur.provider) {
            dsoId = option.value; regionId = option.region; this.group = group
        }
        _groups.value = cache.getGroups(Constants.dtekTypeOf(option.value))
        _state.value = cur.copy(dso = option, group = group)
    }

    fun setGroup(group: String) {
        val cur = _state.value
        cache.updateSelect(cur.provider) { this.group = group }
        _state.value = cur.copy(group = group)
    }

    /**
     * Порівнює кешований список груп зі свіжим (він приходить разом із розкладом).
     * Якщо набір змінився — оновлює кеш і селект. Повертає true, якщо вибрану групу
     * довелося скинути: тоді розклад треба завантажити знову.
     */
    fun updateGroups(dsoKey: String, fresh: List<String>): Boolean {
        if (dsoKey.isEmpty() || dsoKey == Constants.NONE || fresh.isEmpty()) return false
        if (cache.getGroups(dsoKey) == fresh) return false

        cache.setGroups(dsoKey, fresh)

        val cur = _state.value
        if (Constants.dtekTypeOf(cur.dsoId) != dsoKey) return false
        _groups.value = fresh

        if (cur.group == Constants.DEFAULT_QUEUE || cur.group in fresh) return false
        setGroup(Constants.DEFAULT_QUEUE)
        return true
    }
}
