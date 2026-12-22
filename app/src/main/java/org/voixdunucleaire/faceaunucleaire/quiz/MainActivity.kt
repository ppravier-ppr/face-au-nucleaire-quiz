package org.voixdunucleaire.faceaunucleaire.quiz

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import org.voixdunucleaire.faceaunucleaire.quiz.ui.MainApp
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.FaceAuNucleaireTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = (application as QuizApplication).container.quizRepository
        setContent {
            FaceAuNucleaireTheme {
                MainApp(repository = repository)
            }
        }
    }
}
