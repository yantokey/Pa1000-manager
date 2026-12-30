package com.korgtools.pa1000manager

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

private enum class MainTab(val label: String) {
    DASHBOARD("Dashboard"),
    STYLE("Style"),
    AUTO_LINK("Auto Link"),
    BACKUP("Backup")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Pa1000ManagerApp()
            }
        }
    }
}

@Composable
private fun Pa1000ManagerApp() {
    var currentTab by remember { mutableStateOf(MainTab.DASHBOARD) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                MainTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = { Text(tab.label.take(1)) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        val contentModifier = Modifier.padding(innerPadding)
        when (currentTab) {
            MainTab.DASHBOARD -> DashboardScreen(modifier = contentModifier)
            MainTab.STYLE -> StyleScreen(modifier = contentModifier)
            MainTab.AUTO_LINK -> AutoLinkScreen(
                modifier = contentModifier,
                onBackToDashboard = { currentTab = MainTab.DASHBOARD }
            )
            MainTab.BACKUP -> AutoLinkScreen(
                modifier = contentModifier,
                onBackToDashboard = { currentTab = MainTab.DASHBOARD }
            )
        }
    }
}
