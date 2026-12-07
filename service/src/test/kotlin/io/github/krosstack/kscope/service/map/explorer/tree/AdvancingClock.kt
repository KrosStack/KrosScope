package io.github.krosstack.kscope.service.map.explorer.tree

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

internal class AdvancingClock(private var now: Instant) : Clock() {
    var calls: Int = 0
        private set

    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = Clock.fixed(now, zone)

    override fun instant(): Instant {
        calls++
        return now
    }

    fun advance(seconds: Long) {
        now = now.plusSeconds(seconds)
    }
}
