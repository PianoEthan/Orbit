package com.qx.orbit.bili.data.api

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WbiKeyStoreTest {
    @Test
    fun concurrentColdStartFetchesOnce() = runTest {
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var calls = 0
        val store = WbiKeyStore {
            calls++
            entered.complete(Unit)
            release.await()
            "key"
        }

        val jobs = List(100) { async { store.get() } }
        entered.await()
        runCurrent()
        assertEquals(1, calls)
        release.complete(Unit)
        assertEquals(List(100) { "key" }, jobs.awaitAll())
        assertEquals(1, calls)
    }

    @Test
    fun failureIsNotCachedAndCanBeRetried() = runTest {
        var calls = 0
        val store = WbiKeyStore {
            calls++
            if (calls == 1) error("offline") else "key"
        }

        try {
            store.get()
            fail("Expected fetch failure")
        } catch (_: IllegalStateException) {
        }
        assertEquals("key", store.get())
        assertEquals(2, calls)
    }

    @Test
    fun emptyResultIsNotCached() = runTest {
        var calls = 0
        val store = WbiKeyStore {
            calls++
            if (calls == 1) "" else "key"
        }

        assertEquals("", store.get())
        assertEquals("key", store.get())
        assertEquals(2, calls)
    }

    @Test
    fun cancellationDoesNotPoisonLaterLoads() = runTest {
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        val store = WbiKeyStore {
            calls++
            gate.await()
            "key"
        }

        val job = launch { store.get() }
        runCurrent()
        job.cancelAndJoin()
        gate.complete(Unit)
        assertEquals("key", store.get())
        assertEquals(2, calls)
    }
}
