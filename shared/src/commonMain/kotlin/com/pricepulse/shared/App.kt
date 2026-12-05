package com.pricepulse.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import com.pricepulse.shared.ui.DetailScreen
import com.pricepulse.shared.ui.FormScreen
import com.pricepulse.shared.ui.ListScreen
import com.pricepulse.shared.ui.PickerScreen
import com.pricepulse.shared.ui.PricePulseTheme

sealed interface Screen {
    data object List : Screen
    data object Form : Screen
    data object Picker : Screen
    data class Detail(val id: Long) : Screen
}

@Composable
fun App() {
    val stack = remember { mutableStateListOf<Screen>(Screen.List) }
    val pending by NavBus.pending.collectAsState()

    LaunchedEffect(pending) {
        pending?.let { id ->
            while (stack.size > 1) stack.removeAt(stack.lastIndex)
            stack.add(Screen.Detail(id))
            NavBus.pending.value = null
        }
    }

    fun pop() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }

    BackHandlerCompat(enabled = stack.size > 1) { pop() }

    PricePulseTheme {
        when (val s = stack.last()) {
            Screen.List -> ListScreen(
                onAdd = { FormController.startNew(); stack.add(Screen.Form) },
                onOpen = { stack.add(Screen.Detail(it)) },
                onEdit = { FormController.startEdit(it); stack.add(Screen.Form) }
            )
            Screen.Form -> FormScreen(
                onBack = ::pop,
                onMark = { stack.add(Screen.Picker) },
                onSaved = ::pop
            )
            Screen.Picker -> PickerScreen(onBack = ::pop, onDone = ::pop)
            is Screen.Detail -> DetailScreen(
                id = s.id,
                onBack = ::pop,
                onEdit = { FormController.startEdit(s.id); stack.add(Screen.Form) }
            )
        }
        PlatformPromptsHost()
    }
}
