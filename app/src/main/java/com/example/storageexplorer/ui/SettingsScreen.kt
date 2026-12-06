package com.example.storageexplorer.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: ExplorerViewModel, themeMode: Int, onThemeChange: (Int) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TopAppBar(title = { Text("Settings") })
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(
                "Theme",
                modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            listOf("Follow system", "Light", "Dark").forEachIndexed { i, label ->
                ListItem(
                    modifier = Modifier.clickable { onThemeChange(i) },
                    leadingContent = { RadioButton(selected = themeMode == i, onClick = null) },
                    headlineContent = { Text(label) }
                )
            }
            HorizontalDivider()
            Text(
                "Files",
                modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            ListItem(
                modifier = Modifier.clickable { vm.updateShowHidden(!vm.showHidden) },
                headlineContent = { Text("Show hidden files") },
                supportingContent = { Text("Files and folders starting with a dot") },
                trailingContent = { Switch(checked = vm.showHidden, onCheckedChange = null) }
            )
            HorizontalDivider()
            ListItem(
                headlineContent = { Text("Storage Explorer Ultimate") },
                supportingContent = { Text("Version 1.0.0 • Works fully offline. No data leaves your device.") }
            )
        }
    }
}
