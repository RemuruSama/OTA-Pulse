package com.abhinav.otapulse.app

import org.junit.Assert.assertTrue
import org.junit.Test
import timber.log.Timber

class LoggingAndCrashTest {

    @Test
    fun testTimberPlantAndLog() {
        val loggedMessages = mutableListOf<String>()
        val testTree = object : Timber.Tree() {
            override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
                loggedMessages.add("[$priority/$tag] $message")
            }
        }

        Timber.plant(testTree)
        try {
            Timber.tag("CrashTest").d("Debug test message")
            Timber.tag("CrashTest").e(RuntimeException("Simulated crash"), "Crash test error")

            assertTrue(loggedMessages.any { it.contains("Debug test message") })
            assertTrue(loggedMessages.any { it.contains("Crash test error") })
        } finally {
            Timber.uproot(testTree)
        }
    }

    @Test
    fun testUncaughtExceptionHandlerChain() {
        var defaultHandlerCalled = false
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()

        val mockDefaultHandler = Thread.UncaughtExceptionHandler { _, _ ->
            defaultHandlerCalled = true
        }

        Thread.setDefaultUncaughtExceptionHandler(mockDefaultHandler)

        var customLogged = false
        val wrappedHandler = Thread.UncaughtExceptionHandler { thread, throwable ->
            customLogged = true
            mockDefaultHandler.uncaughtException(thread, throwable)
        }

        Thread.setDefaultUncaughtExceptionHandler(wrappedHandler)

        try {
            val testThread = Thread.currentThread()
            val testException = IllegalStateException("Test crash")
            Thread.getDefaultUncaughtExceptionHandler()?.uncaughtException(testThread, testException)

            assertTrue(customLogged)
            assertTrue(defaultHandlerCalled)
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(previousHandler)
        }
    }
}
