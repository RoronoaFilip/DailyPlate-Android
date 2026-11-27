package app.dailyplate.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import app.dailyplate.android.data.DailyPlateDatabase
import app.dailyplate.android.data.DailyPlateRepository
import app.dailyplate.android.ui.DailyPlateApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = DailyPlateRepository(DailyPlateDatabase.get(this))
        setContent { DailyPlateApp(repository) }
    }
}
