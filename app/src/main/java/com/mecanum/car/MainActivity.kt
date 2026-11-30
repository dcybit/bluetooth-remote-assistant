package com.mecanum.car

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.mecanum.car.ui.AppNav
import com.mecanum.car.ui.theme.MecanumTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MecanumTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
                    AppNav()
                }
            }
        }
    }
}
