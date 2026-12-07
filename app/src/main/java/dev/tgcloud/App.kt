package dev.tgcloud

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.room.Room
import dev.tgcloud.core.SecureStore
import dev.tgcloud.core.Tg
import dev.tgcloud.data.AppDb
import dev.tgcloud.data.FileRepo
import dev.tgcloud.data.RoomFileRepo

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Graph.init(this)
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("transfers", "Transfers", NotificationManager.IMPORTANCE_LOW))
    }
}

/** Simple service locator (manual DI). */
object Graph {
    lateinit var store: SecureStore
    lateinit var db: AppDb
    lateinit var repo: FileRepo
    var premium: Boolean = false

    fun init(ctx: Context) {
        store = SecureStore(ctx)
        db = Room.databaseBuilder(ctx, AppDb::class.java, "files.db").build()
        repo = RoomFileRepo(db.dao())
        if (store.hasCreds) Tg.init(ctx, store.apiId, store.apiHash, store.dbKey())
    }
}
