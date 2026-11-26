package com.mystudytracker

import android.app.Application
import com.mystudytracker.data.local.AppDatabase

class StudyApp : Application() {
    val database by lazy { AppDatabase.build(this) }
}
