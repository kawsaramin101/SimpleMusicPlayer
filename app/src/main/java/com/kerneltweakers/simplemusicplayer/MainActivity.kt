package com.kerneltweakers.simplemusicplayer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.kerneltweakers.simplemusicplayer.ui.screens.HomeScreen
import com.kerneltweakers.simplemusicplayer.ui.theme.SimpleMusicTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SimpleMusicTheme {
                HomeScreen()
            }
        }
    }
}
