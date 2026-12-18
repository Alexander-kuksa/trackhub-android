package com.trackhub

import org.junit.Assert.assertEquals
import org.junit.Test

class AdvertisingConsentTest {
    @Test fun onlyExplicitPermissionAndBothSwitchesEnableGAID() {
        val states = listOf(false, true)
        for (host in states) for (remote in states) for (granted in states) {
            val enabled = TrackHub.shouldCollectAdvertisingId(host, remote)
            assertEquals(host && remote && granted, TrackHub.canUseAdvertisingId(enabled, granted))
        }
    }
}
