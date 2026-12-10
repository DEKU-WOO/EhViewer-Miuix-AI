package com.ehviewer.core.database

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.ehviewer.core.DesktopDirs
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import okio.Path

// 桌面端数据库目录与偏好/Cookie 同源（DesktopDirs）
@PublishedApi
internal val databasesDir: Path get() = DesktopDirs.databasesDir

// 与 Android 端保持一致：使用单线程调度器避免 Room 2.8.5 syncTriggers 跨挂起点持有 ReentrantLock 切线程崩溃
@PublishedApi
internal val roomQueryDispatcher: CoroutineDispatcher = Executors.newSingleThreadExecutor { runnable ->
    Thread(runnable, "RoomQuery").apply { isDaemon = true }
}.asCoroutineDispatcher()

actual fun getDatabasePath(name: String): Path = databasesDir / name

actual inline fun <reified T : RoomDatabase> roomDb(
    name: String,
    builder: RoomDatabase.Builder<T>.() -> Unit,
): T {
    // 调用方语义与 Android 一致：传纯文件名时落到数据目录；已是完整路径则原样使用
    val path = if (name.contains('/') || name.contains('\\')) {
        name
    } else {
        (databasesDir / name).toString()
    }
    return Room.databaseBuilder<T>(path)
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(roomQueryDispatcher)
        .apply(builder)
        .build()
}
