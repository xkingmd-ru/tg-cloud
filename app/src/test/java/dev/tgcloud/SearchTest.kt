package dev.tgcloud

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.tgcloud.data.AppDb
import dev.tgcloud.data.FileEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class SearchTest {
    private lateinit var db: AppDb

    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDb::class.java)
            .allowMainThreadQueries().build()
        runBlocking {
            db.dao().upsert(FileEntity(1, 10, "report.pdf", 100, "", 1, tags = "work,finance"))
            db.dao().upsert(FileEntity(2, 11, "photo.jpg", 200, "", 2, tags = "personal"))
        }
    }
    @After fun teardown() = db.close()

    @Test fun searchByName() = runBlocking {
        assertEquals(listOf("report.pdf"), db.dao().search("report").first().map { it.name })
    }
    @Test fun searchByTag() = runBlocking {
        assertEquals(listOf("photo.jpg"), db.dao().search("personal").first().map { it.name })
    }
    @Test fun emptyQueryReturnsAll() = runBlocking {
        assertEquals(2, db.dao().search("").first().size)
    }
    @Test fun metaUpdateChangesSearch() = runBlocking {
        db.dao().setMeta(2, "work", "moved folder")
        assertEquals(2, db.dao().search("work").first().size)
    }
}
