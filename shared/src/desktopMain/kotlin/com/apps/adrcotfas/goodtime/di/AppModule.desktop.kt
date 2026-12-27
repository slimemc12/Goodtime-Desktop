/**
 *     Goodtime Productivity
 *     Copyright (C) Adrian Cotfas
 *
 *     This program is free software: you can redistribute it and/or modify
 *     it under the terms of the GNU General Public License as published by
 *     the Free Software Foundation, either version 3 of the License, or
 *     (at your option) any later version.
 *
 *     This program is distributed in the hope that it will be useful,
 *     but WITHOUT ANY WARRANTY; without even the implied warranty of
 *     MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *     GNU General Public License for more details.
 *
 *     You should have received a copy of the GNU General Public License
 *     along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.apps.adrcotfas.goodtime.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.room.RoomDatabase
import com.apps.adrcotfas.goodtime.bl.DesktopCompletionEvents
import com.apps.adrcotfas.goodtime.bl.EventListener
import com.apps.adrcotfas.goodtime.bl.TimerStatePersistenceListener
import com.apps.adrcotfas.goodtime.bl.TimerStateRestoration
import com.apps.adrcotfas.goodtime.common.DesktopLinks
import com.apps.adrcotfas.goodtime.common.FeedbackHelper
import com.apps.adrcotfas.goodtime.common.InstallDateProvider
import com.apps.adrcotfas.goodtime.common.TimeFormatProvider
import com.apps.adrcotfas.goodtime.common.UrlOpener
import com.apps.adrcotfas.goodtime.data.local.DATABASE_NAME
import com.apps.adrcotfas.goodtime.data.local.ProductivityDatabase
import kotlinx.coroutines.CoroutineScope
import okio.FileSystem
import okio.Path.Companion.toPath
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.module
import java.nio.file.Files
import java.nio.file.Path
import java.text.DateFormat
import java.text.SimpleDateFormat

private fun dataDirectory(): Path {
    val local = System.getenv("LOCALAPPDATA") ?: System.getProperty("user.home")
    val path = System.getProperty("goodtime.dataDir")?.let { Path.of(it) } ?: Path.of(local, "Goodtime")
    return Files.createDirectories(path.toAbsolutePath())
}

actual val platformModule: Module =
    module {
        single<Path> { dataDirectory() }
        single<FileSystem> { FileSystem.SYSTEM }
        single(named(DB_PATH_KEY)) { get<Path>().resolve(DATABASE_NAME).toString() }
        single<RoomDatabase.Builder<ProductivityDatabase>> {
            Room.databaseBuilder<ProductivityDatabase>(name = get<String>(named(DB_PATH_KEY)))
        }
        single<DataStore<Preferences>>(named(SETTINGS_NAME)) {
            val path = get<Path>().resolve(SETTINGS_FILE_NAME)
            PreferenceDataStoreFactory.createWithPath(
                scope = get(named(IO_SCOPE)),
                produceFile = { path.toString().toPath() },
            )
        }
        single { TimerStateRestoration(get(), get(), getWith("TimerStateRestoration")) }
        single { DesktopCompletionEvents(get()) }
        single<List<EventListener>> {
            listOf(
                get<DesktopCompletionEvents>(),
                TimerStatePersistenceListener(
                    get(),
                    get(),
                    get<CoroutineScope>(named(IO_SCOPE)),
                    getWith("TimerStatePersistence"),
                ),
            )
        }
        single { DesktopLinks(get(named(IO_SCOPE))) }
        single<UrlOpener> { get<DesktopLinks>() }
        single<FeedbackHelper> { get<DesktopLinks>() }
        single<TimeFormatProvider> {
            object : TimeFormatProvider {
                override fun is24HourFormat(): Boolean {
                    val format = DateFormat.getTimeInstance(DateFormat.SHORT) as? SimpleDateFormat
                    return format?.toPattern()?.contains('a') != true
                }
            }
        }
        // The desktop build has no store review flow.
        single<InstallDateProvider> {
            object : InstallDateProvider {
                override fun isInstallOlderThan10Days() = false
            }
        }
    }
