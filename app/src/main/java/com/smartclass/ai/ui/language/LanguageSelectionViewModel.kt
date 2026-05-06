package com.smartclass.ai.ui.language

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartclass.ai.util.LanguagePreferenceStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LanguageSelectionUiState(
    val selectedCode: String = "",  // "" = nothing chosen yet
    val isSaving: Boolean = false,
    val saved: Boolean = false      // triggers navigation
)

class LanguageSelectionViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(LanguageSelectionUiState())
    val uiState: StateFlow<LanguageSelectionUiState> = _uiState.asStateFlow()

    fun selectLanguage(code: String) {
        _uiState.value = _uiState.value.copy(selectedCode = code)
    }

    /**
     * Persists the selected language code and signals the screen to navigate.
     * The Activity will be recreated by the caller so the new locale is applied.
     */
    fun confirmSelection(context: Context) {
        val code = _uiState.value.selectedCode.ifBlank { return }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true)
            LanguagePreferenceStore.saveLanguage(context, code)
            _uiState.value = _uiState.value.copy(isSaving = false, saved = true)
        }
    }
}
