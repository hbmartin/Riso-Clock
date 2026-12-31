package me.haroldmartin.risoclock.stopwatch

internal interface StopwatchActions {
    fun start()

    fun stop()

    fun lap()

    fun reset()
}
