package com.beehepbe.nywall

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("cfg", Context.MODE_PRIVATE)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) { Settings(prefs, ::setWallpaper) }
            }
        }
    }

    private fun setWallpaper() {
        startActivity(
            Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(
                WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                ComponentName(this, NewYearWallpaperService::class.java)
            )
        )
    }
}

@Composable
private fun Settings(prefs: SharedPreferences, onSet: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    val k = if (tab == 0) "home" else "lock"
    var speed by remember(k) { mutableFloatStateOf(prefs.getFloat("${k}_speed", 1f)) }
    var y by remember(k) { mutableFloatStateOf(prefs.getFloat("${k}_y", 0.16f)) }
    val speedText = "%.1f".format(speed)

    Column(
        Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("❄ TÄZE ÝYL ❄", fontSize = 28.sp, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(12.dp))
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Esasy ekran") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Gulp ekran") })
        }
        Spacer(Modifier.height(16.dp))

        Box(
            Modifier.height(240.dp).aspectRatio(0.5f).clip(RoundedCornerShape(16.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF140B3A), Color(0xFFD81B60), Color(0xFFFF8F00))))
        ) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.weight(y))
                Text("TÄZE ÝYLA", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Black)
                Text("00 : 00 : 00 : 00", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f - y))
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("Gar tizligi: ${speedText}x")
        Slider(
            value = speed,
            onValueChange = { speed = it; prefs.edit().putFloat("${k}_speed", it).apply() },
            valueRange = 0.2f..3f
        )
        Text("Sanawyň ýeri: ýokary ← → aşak")
        Slider(
            value = y,
            onValueChange = { y = it; prefs.edit().putFloat("${k}_y", it).apply() },
            valueRange = 0.08f..0.80f
        )

        Spacer(Modifier.height(16.dp))
        Button(onClick = onSet) { Text("Wallpaper goý") }
        Spacer(Modifier.height(8.dp))
        Text(
            "Açylan penjirede Esasy ekran, Gulp ekran ýa-da ikisini saýlaň.",
            fontSize = 13.sp
        )
    }
}
