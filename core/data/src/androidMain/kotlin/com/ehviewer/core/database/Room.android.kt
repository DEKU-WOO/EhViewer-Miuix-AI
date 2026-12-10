package com.ehviewer.core.database

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.driver.AndroidSQLiteDriver
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import okio.Path.Companion.toOkioPath
import splitties.init.appCtx

// Room 2.8.5 的 TriggerBasedInvalidationTracker.syncTriggers 在持有内部 ReentrantLock
// 期间跨越挂起点（connection.withTransaction），若运行在多线程 Dispatchers.IO 上，
// 协程恢复或取消时切换工作线程会在 unlock() 触发 IllegalMonitorStateException。
// 使用单线程 ExecutorCoroutineDispatcher 保证 Room 内部协程严格的线程亲和性。
@PublishedApi
internal val roomQueryDispatcher: CoroutineDispatcher = Executors.newSingleThreadExecutor { runnable ->
    Thread(runnable, "RoomQuery").apply { isDaemon = true }
}.asCoroutineDispatcher()

actual inline fun <reified T : RoomDatabase> roomDb(
    name: String,
    builder: RoomDatabase.Builder<T>.() -> Unit,
) = Room.databaseBuilder<T>(appCtx, name)
    .setDriver(AndroidSQLiteDriver())
    .setQueryCoroutineContext(roomQueryDispatcher)
    .apply(builder)
    .build()

actual fun getDatabasePath(name: String) = appCtx.getDatabasePath(name).toOkioPath()
