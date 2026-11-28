package com.dda.livetransit.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.dda.livetransit.ui.livemap.LiveMapScreen
import com.dda.livetransit.ui.screens.SimplePlaceholderScreen

@Composable
fun DdaApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Live kaart", "Lijnen", "Haltes", "Favorieten", "Instellingen")
    val icons = listOf(Icons.Default.Map, Icons.Default.DirectionsBus, Icons.Default.Place, Icons.Default.Favorite, Icons.Default.Settings)

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, label ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(icons[index], contentDescription = label) },
                        label = { Text(label) }
                    )
                }
            }
        }
    ) { padding ->
        when (selectedTab) {
            0 -> LiveMapScreen(modifier = Modifier.padding(padding))
            1 -> SimplePlaceholderScreen("Lijnen", "Lijnbrowser en route 42-weergave worden hier geïntegreerd.", modifier = Modifier.padding(padding))
            2 -> SimplePlaceholderScreen("Haltes", "Haltezoeken, vertrektijden en favorieten worden hier geïntegreerd.", modifier = Modifier.padding(padding))
            3 -> SimplePlaceholderScreen("Favorieten", "Favoriete lijnen, haltes en routes.", modifier = Modifier.padding(padding))
            4 -> SimplePlaceholderScreen("Instellingen", "Taal, verversing, kaartlagen, notificaties en privacy.", modifier = Modifier.padding(padding))
        }
    }
}
