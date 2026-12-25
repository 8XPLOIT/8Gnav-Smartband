package com.nemospiritgeek.band9pronav.data

import com.nemospiritgeek.band9pronav.model.NavRoute
import com.nemospiritgeek.band9pronav.model.NavState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object RouteBus {
    private val _state = MutableStateFlow(NavState())
    val state: StateFlow<NavState> = _state.asStateFlow()

    private val _route = MutableStateFlow<NavRoute?>(null)
    val route: StateFlow<NavRoute?> = _route.asStateFlow()

    fun setRoute(navRoute: NavRoute?) {
        _route.value = navRoute
    }

    fun updateState(navState: NavState) {
        _state.value = navState
    }

    fun resetState() {
        _state.value = NavState()
    }
}
