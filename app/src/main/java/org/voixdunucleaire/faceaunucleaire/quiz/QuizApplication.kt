package org.voixdunucleaire.faceaunucleaire.quiz

import android.app.Application
import org.voixdunucleaire.faceaunucleaire.quiz.di.AppContainer

class QuizApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
