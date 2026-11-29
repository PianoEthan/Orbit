package com.qx.orbit.bili.presentation.player

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlin.coroutines.coroutineContext

/**
 * Starts the two independent parts of player preparation together.
 *
 * The media result is published as soon as it is ready; a slow or failed
 * danmaku load must never hold up the first video frame. A newer load cancels
 * the previous generation and prevents stale callbacks from being delivered.
 */
class PlayerLoadCoordinator(
    private val scope: CoroutineScope
) {
    @Volatile
    private var generation = 0L
    private var activeJob: Job? = null

    @Synchronized
    fun <T> load(
        media: suspend CoroutineScope.() -> T,
        danmaku: suspend () -> Unit,
        onMediaReady: (T) -> Unit = {},
        onMediaFailure: (Throwable) -> Unit = {},
        onDanmakuFailure: (Throwable) -> Unit = {}
    ): Job {
        val request = ++generation
        activeJob?.cancel()

        val job = scope.launch(start = CoroutineStart.LAZY) {
            supervisorScope {
                launch {
                    try {
                        danmaku()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        coroutineContext.ensureActive()
                        if (request == generation) {
                            runCatching { onDanmakuFailure(failure) }
                        }
                    }
                }

                try {
                    val result = media()
                    coroutineContext.ensureActive()
                    if (request == generation) onMediaReady(result)
                } catch (cancelled: CancellationException) {
                    coroutineContext.cancelChildren()
                    throw cancelled
                } catch (failure: Exception) {
                    coroutineContext.cancelChildren()
                    if (request == generation) {
                        runCatching { onMediaFailure(failure) }
                    }
                }
            }
        }

        activeJob = job
        job.invokeOnCompletion {
            synchronized(this) {
                if (activeJob === job) activeJob = null
            }
        }
        job.start()
        return job
    }

    @Synchronized
    fun cancel() {
        generation++
        activeJob?.cancel()
        activeJob = null
    }
}
