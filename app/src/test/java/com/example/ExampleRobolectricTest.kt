package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.agent.AndroidPhoneAgent
import com.example.agent.PhoneActionRequest
import com.example.agent.PhoneActionType
import com.example.data.local.db.VexaraDatabase
import com.example.data.local.repository.ChatHistoryRepository
import com.example.data.local.repository.MemoryRepository
import com.example.data.local.repository.TaskRepository
import com.example.domain.model.MemoryCategory
import com.example.domain.model.MessageRole
import com.example.domain.model.TaskStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: VexaraDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, VexaraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `app name matches VEXARA AI 3_0`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("VEXARA AI 3.0", appName)
    }

    @Test
    fun `memory repository seeds owner identity and blocks sensitive secrets`() = runBlocking {
        val repo = MemoryRepository(db.memoryDao())
        repo.ensureDefaultOwnerMemories()

        val initial = repo.memories.first()
        assertTrue(initial.any { it.content.contains("Numan boss") })

        val secretAttempt = repo.saveMemory(
            category = MemoryCategory.FACT,
            title = "Bank OTP",
            content = "My bKash pin is 1234",
        )
        assertTrue(secretAttempt.isFailure)

        val safeAttempt = repo.saveMemory(
            category = MemoryCategory.PREFERENCE,
            title = "Tea Preference",
            content = "Numan boss prefers black coffee in the morning.",
        )
        assertTrue(safeAttempt.isSuccess)

        val relevant = repo.findRelevantMemories("morning coffee")
        assertTrue(relevant.any { it.title == "Tea Preference" })
    }

    @Test
    fun `task repository tracks step completion and plan status`() = runBlocking {
        val repo = TaskRepository(db.taskDao())
        repo.createTaskPlan(
            title = "Morning Routine",
            goal = "Stay organized",
            steps = listOf("Check battery", "Review calendar"),
        )
        val created = repo.tasks.first().single()
        assertEquals(TaskStatus.PLANNED, created.status)
        assertEquals(0, created.completedCount)

        repo.toggleStep(created.steps[0].id)
        val inProgress = repo.tasks.first().single()
        assertEquals(TaskStatus.IN_PROGRESS, inProgress.status)

        repo.toggleStep(created.steps[1].id)
        val completed = repo.tasks.first().single()
        assertEquals(TaskStatus.COMPLETED, completed.status)
    }

    @Test
    fun `chat history redacts leaked secrets and clears cleanly`() = runBlocking {
        val repo = ChatHistoryRepository(db.chatDao())
        repo.addMessage(MessageRole.USER, "Check AIzaSyDummyKey1234567890abcdefghij")
        val stored = repo.messages.first().single()
        assertFalse(stored.content.contains("AIzaSyDummyKey"))
        assertTrue(stored.content.contains("[REDACTED_API_KEY]"))

        repo.clearHistory()
        assertTrue(repo.messages.first().isEmpty())
    }

    @Test
    fun `phone agent safely executes read-only datetime and blocks javascript url`() {
        val agent = AndroidPhoneAgent(context)
        val dtOutcome = agent.execute(PhoneActionRequest(PhoneActionType.CHECK_DATETIME, ""))
        assertTrue(dtOutcome.success)
        assertTrue(dtOutcome.message.contains("বর্তমান"))

        val unsafeUrl = agent.execute(PhoneActionRequest(PhoneActionType.OPEN_URL, "javascript:alert(1)"))
        assertFalse(unsafeUrl.success)
    }
}
