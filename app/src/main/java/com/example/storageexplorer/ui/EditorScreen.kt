package com.example.storageexplorer.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(file: File, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var original by remember(file) { mutableStateOf<String?>(null) }
    var text by remember(file) { mutableStateOf("") }
    var confirmDiscard by remember { mutableStateOf(false) }

    LaunchedEffect(file) {
        val r = withContext(Dispatchers.IO) { runCatching { file.readText() } }
        r.onSuccess { original = it; text = it }
        r.onFailure {
            Toast.makeText(ctx, "Can't read file: ${it.message}", Toast.LENGTH_SHORT).show()
            onClose()
        }
    }

    val dirty = original != null && text != original
    BackHandler { if (dirty) confirmDiscard = true else onClose() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(file.name + if (dirty) " •" else "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = { if (dirty) confirmDiscard = true else onClose() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
                actions = {
                    IconButton(
                        enabled = dirty,
                        onClick = {
                            scope.launch {
                                val snapshot = text
                                val r = withContext(Dispatchers.IO) { runCatching { file.writeText(snapshot) } }
                                if (r.isSuccess) {
                                    original = snapshot
                                    Toast.makeText(ctx, "Saved", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(ctx, "Save failed", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    ) { Icon(Icons.Filled.Save, "Save") }
                }
            )
        }
    ) { pad ->
        if (original == null) {
            Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.padding(pad).fillMaxSize().padding(8.dp),
                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp)
            )
        }
    }

    if (confirmDiscard) {
        ConfirmDialog(
            title = "Discard changes?",
            text = "Your unsaved edits to ${file.name} will be lost.",
            confirmLabel = "Discard",
            onConfirm = { confirmDiscard = false; onClose() },
            onDismiss = { confirmDiscard = false }
        )
    }
}
