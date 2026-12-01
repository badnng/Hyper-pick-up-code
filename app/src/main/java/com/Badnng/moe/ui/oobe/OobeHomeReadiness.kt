package com.Badnng.moe.ui.oobe

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

internal object OobeHomeReadiness {
    private val mutableReady = MutableStateFlow(false)
    private val mutableWelcomeSourceReleaseRequested = MutableStateFlow(false)
    private val mutableWelcomeSinkDismissRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    val ready: StateFlow<Boolean> = mutableReady.asStateFlow()
    val welcomeSourceReleaseRequested: StateFlow<Boolean> =
        mutableWelcomeSourceReleaseRequested.asStateFlow()
    val welcomeSinkDismissRequests: SharedFlow<Unit> =
        mutableWelcomeSinkDismissRequests.asSharedFlow()
    val isReady: Boolean
        get() = mutableReady.value

    fun reset() {
        mutableReady.value = false
        mutableWelcomeSourceReleaseRequested.value = false
    }

    fun markReady() {
        mutableReady.value = true
    }

    fun releaseWelcomeSource() {
        mutableWelcomeSourceReleaseRequested.value = true
    }

    fun restoreWelcomeSource() {
        mutableWelcomeSourceReleaseRequested.value = false
    }

    fun requestWelcomeSinkDismiss() {
        mutableWelcomeSinkDismissRequests.tryEmit(Unit)
    }
}
