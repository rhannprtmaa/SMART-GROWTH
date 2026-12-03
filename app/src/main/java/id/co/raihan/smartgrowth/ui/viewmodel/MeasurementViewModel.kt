package id.co.raihan.smartgrowth.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.co.raihan.smartgrowth.data.model.ChildSummary
import id.co.raihan.smartgrowth.data.model.MeasurementRecord
import id.co.raihan.smartgrowth.data.supabase.PosyanduService
import id.co.raihan.smartgrowth.data.utils.PosyanduErrors
import id.co.raihan.smartgrowth.data.utils.PosyanduRules
import id.co.raihan.smartgrowth.data.utils.RuleResult
import id.co.raihan.smartgrowth.ui.common.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

/**
 * Form pengukuran Kader (KDR-06/KDR-07).
 *
 * Form hanya menerima input numerik, memvalidasi dengan aturan yang sama
 * seperti RPC, dan mendeteksi mode koreksi bila pengukuran tanggal tersebut
 * sudah ada. Penyimpanan selalu lewat `save_measurement`, bukan insert tabel.
 */

data class MeasurementFormState(
    val weightKg: String = "",
    val heightCm: String = "",
    val headCm: String = "",
    val armCm: String = "",
    val isCorrection: Boolean = false,
    val isLoadingExisting: Boolean = false,
    val error: String? = null,
)

class MeasurementViewModel(
    private val service: PosyanduService = PosyanduService(),
) : ViewModel() {

    private val _formState = MutableStateFlow(MeasurementFormState())
    val formState: StateFlow<MeasurementFormState> = _formState.asStateFlow()

    private val _saveState = MutableStateFlow<UiState<MeasurementRecord>>(UiState.Empty)
    val saveState: StateFlow<UiState<MeasurementRecord>> = _saveState.asStateFlow()

    private val _childState = MutableStateFlow<UiState<ChildSummary>>(UiState.Empty)
    val childState: StateFlow<UiState<ChildSummary>> = _childState.asStateFlow()

    /** Muat identitas anak dan pengukuran yang sudah ada untuk tanggal ini. */
    fun load(date: LocalDate, childId: Int) {
        loadChild(childId)
        loadExisting(date, childId)
    }

    fun loadChild(childId: Int) {
        _childState.value = UiState.Loading
        viewModelScope.launch {
            service.getChild(childId)
                .onSuccess { _childState.value = UiState.Success(it) }
                .onFailure {
                    _childState.value = UiState.Error(PosyanduErrors.message(it))
                }
        }
    }

    /** Muat pengukuran yang sudah ada agar form masuk mode koreksi. */
    fun loadExisting(date: LocalDate, childId: Int) {
        _formState.update { it.copy(isLoadingExisting = true, error = null) }
        viewModelScope.launch {
            service.getMeasurement(date, childId)
                .onSuccess { record ->
                    _formState.update { state ->
                        if (record == null) {
                            state.copy(
                                weightKg = "",
                                heightCm = "",
                                headCm = "",
                                armCm = "",
                                isCorrection = false,
                                isLoadingExisting = false,
                                error = null
                            )
                        } else {
                            state.copy(
                                weightKg = formatDecimal(record.weightKg),
                                heightCm = formatDecimal(record.heightCm),
                                headCm = formatDecimal(record.headCm),
                                armCm = formatDecimal(record.armCm),
                                isCorrection = true,
                                isLoadingExisting = false
                            )
                        }
                    }
                }
                .onFailure {
                    _formState.update { state ->
                        state.copy(
                            isLoadingExisting = false,
                            error = PosyanduErrors.message(it)
                        )
                    }
                }
        }
    }

    fun onWeightChange(value: String) {
        _formState.update { it.copy(weightKg = sanitizeDecimal(value), error = null) }
    }

    fun onHeightChange(value: String) {
        _formState.update { it.copy(heightCm = sanitizeDecimal(value), error = null) }
    }

    fun onHeadChange(value: String) {
        _formState.update { it.copy(headCm = sanitizeDecimal(value), error = null) }
    }

    fun onArmChange(value: String) {
        _formState.update { it.copy(armCm = sanitizeDecimal(value), error = null) }
    }

    fun save(date: LocalDate, childId: Int) {
        if (_saveState.value is UiState.Loading) return
        // Jangan menimpa pengukuran lama sebelum mode koreksi selesai dimuat.
        if (_formState.value.isLoadingExisting) return

        val state = _formState.value
        val weight = parseDecimal(state.weightKg)
        val height = parseDecimal(state.heightCm)
        val head = parseDecimal(state.headCm)
        val arm = parseDecimal(state.armCm)

        when (val validation = PosyanduRules.validateMeasurement(weight, height, head, arm)) {
            is RuleResult.Blocked -> {
                _formState.update { it.copy(error = validation.reason) }
                return
            }

            RuleResult.Allowed -> Unit
        }

        _saveState.value = UiState.Loading
        viewModelScope.launch {
            service.saveMeasurement(
                date = date,
                childId = childId,
                weightKg = requireNotNull(weight),
                heightCm = requireNotNull(height),
                headCm = head,
                armCm = arm
            ).onSuccess { record ->
                _saveState.value = UiState.Success(record)
                _formState.update {
                    it.copy(error = null, isCorrection = true)
                }
            }.onFailure {
                _saveState.value = UiState.Error(PosyanduErrors.message(it))
                _formState.update { state ->
                    state.copy(error = PosyanduErrors.message(it))
                }
            }
        }
    }

    fun reset() {
        _formState.value = MeasurementFormState()
        _saveState.value = UiState.Empty
    }

    companion object {
        /** Terima titik maupun koma sebagai pemisah desimal. */
        fun parseDecimal(value: String): Double? =
            value.trim()
                .replace(',', '.')
                .takeIf { it.isNotEmpty() }
                ?.toDoubleOrNull()

        fun formatDecimal(value: Double?): String {
            if (value == null) return ""
            return if (value % 1.0 == 0.0) {
                value.toInt().toString()
            } else {
                String.format(Locale.US, "%.2f", value)
                    .trimEnd('0')
                    .trimEnd('.')
            }
        }

        /** Hanya angka dan satu pemisah desimal; koma dinormalkan menjadi titik. */
        fun sanitizeDecimal(value: String): String {
            val filtered = value.replace(',', '.').filter { it.isDigit() || it == '.' }
            val dot = filtered.indexOf('.')
            if (dot < 0) return filtered.take(3)

            val whole = filtered.substring(0, dot).take(3)
            val fraction = filtered.substring(dot + 1)
                .filter { it.isDigit() }
                .take(2)
            return if (fraction.isEmpty()) "$whole." else "$whole.$fraction"
        }
    }
}
