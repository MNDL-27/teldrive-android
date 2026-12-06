package io.github.mndl27.teldrive.core.storage

import java.io.File
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ProfileStoreTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun opensProfileJsonWrittenBeforeApiFamilyWasAdded() = runTest {
        val file = File(temporary.root, "profiles.pb")
        file.writeText(
            """{"profiles":{"default":{"baseUrl":"https://example.com/proxy","lastVerifiedVersion":"2.0.14","updatedAtEpochMs":42}},"generation":7}""",
        )
        val dispatchers = testDispatchers(StandardTestDispatcher(testScheduler))
        val job = SupervisorJob()
        try {
            val store = ProfileStore.create({ file }, Json, dispatchers, job)
            val expected =
                ServerProfile(
                    baseUrl = "https://example.com/proxy",
                    lastVerifiedVersion = "2.0.14",
                    updatedAtEpochMs = 42,
                    apiFamily = ServerApiFamily.Modern,
                )
            assertEquals(ProfileSnapshot(expected, 7, 0), store.snapshot.first())
        } finally {
            job.cancelAndJoin()
        }
    }

    @Test
    fun restoresLegacyProfileAndGenerationAcrossProcessRestart() = runTest {
        val file = File(temporary.root, "profiles.pb")
        val dispatchers = testDispatchers(StandardTestDispatcher(testScheduler))
        val firstJob = SupervisorJob()
        val saved =
            ServerProfile(
                baseUrl = "http://public.example/proxy",
                allowCleartext = true,
                lastVerifiedVersion = "v1.8.3",
                updatedAtEpochMs = 42,
                apiFamily = ServerApiFamily.Legacy183,
            )
        val first = ProfileStore.create({ file }, Json, dispatchers, firstJob)
        assertNull(first.snapshot.first().profile)
        val generation = first.save(saved)
        firstJob.cancelAndJoin()

        val secondJob = SupervisorJob()
        val reopened = ProfileStore.create({ file }, Json, dispatchers, secondJob)
        try {
            assertEquals(ProfileSnapshot(saved, generation, 0), reopened.snapshot.first())
            assertTrue(reopened.clear() > generation)
            val cleared = reopened.snapshot.first()
            assertTrue(reopened.clear() > cleared.generation)
            assertNull(reopened.snapshot.first().profile)
        } finally {
            secondJob.cancelAndJoin()
        }
    }

    @Test
    fun replacesMalformedAndTruncatedPayloads() = runTest {
        val dispatchers = testDispatchers(StandardTestDispatcher(testScheduler))
        for ((index, payload) in listOf("{bad", "").withIndex()) {
            val file = File(temporary.root, "profiles-$index.pb").apply { writeText(payload) }
            val job = SupervisorJob()
            try {
                val store = ProfileStore.create({ file }, Json, dispatchers, job)
                val snapshot = store.snapshot.first()
                assertNull(snapshot.profile)
                assertEquals(1L, snapshot.corruptionEpoch)
                assertEquals(snapshot, store.snapshot.first())
                assertTrue(file.readText().startsWith("{"))
            } finally {
                job.cancelAndJoin()
            }
        }
    }
}
