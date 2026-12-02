package id.co.raihan.smartgrowth.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.co.raihan.smartgrowth.data.model.AttendanceEntry
import id.co.raihan.smartgrowth.data.model.AttendanceSummary
import id.co.raihan.smartgrowth.data.model.ChildSummary
import id.co.raihan.smartgrowth.data.model.PosyanduDate
import id.co.raihan.smartgrowth.data.model.summarizeAttendance
import id.co.raihan.smartgrowth.data.supabase.PosyanduService
import id.co.raihan.smartgrowth.data.utils.PosyanduErrors
import id.co.raihan.smartgrowth.ui.common.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * State bersama layar Posyandu Parent dan Kader.
 *
 * ViewModel ini tidak memutuskan role; RLS dan RPC yang menolak akses. Satu
 * instance dibuat per destination Compose, sehingga state Parent dan Kader
 * tidak berbagi instance. Setelah aksi berhasil, state terkait dimuat ulang.
 */
class PosyanduViewModel(
    private val service: PosyanduService = PosyanduService(),
) : ViewModel() {

    private val _activeDateState = MutableStateFlow<UiState<PosyanduDate>>(UiState.Empty)
    val activeDateState: StateFlow<UiState<PosyanduDate>> = _activeDateState.asStateFlow()

    private val _latestDateState = MutableStateFlow<UiState<PosyanduDate>>(UiState.Empty)
    val latestDateState: StateFlow<UiState<PosyanduDate>> = _latestDateState.asStateFlow()

    private val _datesState = MutableStateFlow<UiState<List<PosyanduDate>>>(UiState.Empty)
    val datesState: StateFlow<UiState<List<PosyanduDate>>> = _datesState.asStateFlow()

    private val _childrenState = MutableStateFlow<UiState<List<ChildSummary>>>(UiState.Empty)
    val childrenState: StateFlow<UiState<List<ChildSummary>>> = _childrenState.asStateFlow()

    private val _attendanceState = MutableStateFlow<UiState<List<AttendanceEntry>>>(UiState.Empty)
    val attendanceState: StateFlow<UiState<List<AttendanceEntry>>> = _attendanceState.asStateFlow()

    private val _attendanceSummary = MutableStateFlow(AttendanceSummary())
    val attendanceSummary: StateFlow<AttendanceSummary> = _attendanceSummary.asStateFlow()

    private val _actionState = MutableStateFlow<UiState<String>>(UiState.Empty)
    val actionState: StateFlow<UiState<String>> = _actionState.asStateFlow()

    /** Muat data awal layar: tanggal aktif, tanggal terakhir, dan tanggal terbaru. */
    fun loadDashboard() {
        loadActiveDate()
        loadLatestDate()
        loadDates()
    }

    fun loadActiveDate() {
        _activeDateState.value = UiState.Loading
        viewModelScope.launch {
            service.getActiveDate()
                .onSuccess { date ->
                    _activeDateState.value =
                        if (date == null) UiState.Empty else UiState.Success(date)
                }
                .onFailure {
                    _activeDateState.value = UiState.Error(PosyanduErrors.message(it))
                }
        }
    }

    fun loadLatestDate() {
        _latestDateState.value = UiState.Loading
        viewModelScope.launch {
            service.getLatestDate()
                .onSuccess { date ->
                    _latestDateState.value =
                        if (date == null) UiState.Empty else UiState.Success(date)
                }
                .onFailure {
                    _latestDateState.value = UiState.Error(PosyanduErrors.message(it))
                }
        }
    }

    fun loadDates() {
        _datesState.value = UiState.Loading
        viewModelScope.launch {
            service.getDates()
                .onSuccess { dates ->
                    _datesState.value =
                        if (dates.isEmpty()) UiState.Empty else UiState.Success(dates)
                }
                .onFailure {
                    _datesState.value = UiState.Error(PosyanduErrors.message(it))
                }
        }
    }

    fun loadChildren() {
        _childrenState.value = UiState.Loading
        viewModelScope.launch {
            service.getChildren()
                .onSuccess { children ->
                    _childrenState.value =
                        if (children.isEmpty()) UiState.Empty else UiState.Success(children)
                }
                .onFailure {
                    _childrenState.value = UiState.Error(PosyanduErrors.message(it))
                }
        }
    }

    fun loadAttendance(date: LocalDate) {
        _attendanceState.value = UiState.Loading
        viewModelScope.launch {
            service.getAttendance(date)
                .onSuccess { entries ->
                    _attendanceSummary.value = summarizeAttendance(entries)
                    _attendanceState.value =
                        if (entries.isEmpty()) UiState.Empty else UiState.Success(entries)
                }
                .onFailure {
                    _attendanceSummary.value = AttendanceSummary()
                    _attendanceState.value = UiState.Error(PosyanduErrors.message(it))
                }
        }
    }

    // ---------------------------------------------------------------
    // Aksi tanggal
    // ---------------------------------------------------------------

    fun openDate(date: LocalDate) {
        launchAction(
            successMessage = "Pendaftaran posyandu dibuka.",
            refresh = { refreshDateStates() },
            block = { service.openDate(date) }
        )
    }

    fun updateDate(id: Long, newDate: LocalDate) {
        launchAction(
            successMessage = "Tanggal posyandu diubah.",
            refresh = { refreshDateStates() },
            block = { service.updateDate(id, newDate) }
        )
    }

    fun closeDate(id: Long) {
        launchAction(
            successMessage = "Pendaftaran posyandu ditutup.",
            refresh = { refreshDateStates() },
            block = { service.closeDate(id) }
        )
    }

    fun reopenDate(id: Long) {
        launchAction(
            successMessage = "Pendaftaran posyandu dibuka kembali.",
            refresh = { refreshDateStates() },
            block = { service.reopenDate(id) }
        )
    }

    // ---------------------------------------------------------------
    // Aksi daftar hadir
    // ---------------------------------------------------------------

    fun registerAttendance(date: LocalDate, childIds: List<Int>) {
        launchAction(
            successMessage = "Anak berhasil didaftarkan.",
            refresh = { loadAttendance(date) },
            block = { service.registerAttendance(date, childIds) }
        )
    }

    fun cancelAttendance(date: LocalDate, childId: Int) {
        launchAction(
            successMessage = "Pendaftaran dibatalkan.",
            refresh = { loadAttendance(date) },
            block = { service.cancelAttendance(date, childId) }
        )
    }

    fun addWalkIn(date: LocalDate, childId: Int) {
        launchAction(
            successMessage = "Walk-in berhasil ditambahkan.",
            refresh = { loadAttendance(date) },
            block = { service.addWalkIn(date, childId) }
        )
    }

    // ---------------------------------------------------------------
    // Aksi validasi anak
    // ---------------------------------------------------------------

    fun verifyChild(
        date: LocalDate,
        childId: Int,
        name: String? = null,
        nik: String? = null,
        gender: String? = null,
        birth: LocalDate? = null,
        note: String? = null,
    ) {
        launchAction(
            successMessage = "Data anak terverifikasi.",
            refresh = {
                loadChildren()
                loadAttendance(date)
            },
            block = {
                service.verifyChild(
                    childId = childId,
                    name = name,
                    nik = nik,
                    gender = gender,
                    birth = birth,
                    note = note
                )
            }
        )
    }

    fun rejectChild(date: LocalDate, childId: Int, note: String) {
        launchAction(
            successMessage = "Data anak ditolak.",
            refresh = {
                loadChildren()
                loadAttendance(date)
            },
            block = { service.rejectChild(childId, note) }
        )
    }

    fun clearAction() {
        _actionState.value = UiState.Empty
    }

    // ---------------------------------------------------------------
    // Internal
    // ---------------------------------------------------------------

    private suspend fun refreshDateStates() {
        service.getActiveDate().onSuccess { date ->
            _activeDateState.value =
                if (date == null) UiState.Empty else UiState.Success(date)
        }.onFailure {
            _activeDateState.value = UiState.Error(PosyanduErrors.message(it))
        }

        service.getDates().onSuccess { dates ->
            _datesState.value =
                if (dates.isEmpty()) UiState.Empty else UiState.Success(dates)
            _latestDateState.value =
                dates.firstOrNull()?.let { UiState.Success(it) } ?: UiState.Empty
        }.onFailure {
            _datesState.value = UiState.Error(PosyanduErrors.message(it))
        }
    }

    private fun launchAction(
        successMessage: String,
        refresh: suspend () -> Unit = {},
        block: suspend () -> Result<*>,
    ) {
        if (_actionState.value is UiState.Loading) return
        _actionState.value = UiState.Loading
        viewModelScope.launch {
            val result = block()
            if (result.isSuccess) {
                refresh()
                _actionState.value = UiState.Success(successMessage)
            } else {
                _actionState.value =
                    UiState.Error(PosyanduErrors.message(result.exceptionOrNull()))
            }
        }
    }
}
