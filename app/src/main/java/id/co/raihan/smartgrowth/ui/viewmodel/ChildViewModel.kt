package id.co.raihan.smartgrowth.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.co.raihan.smartgrowth.data.dto.ChildWithMeasureDto
import id.co.raihan.smartgrowth.data.dto.InsertMeasureAiDto
import id.co.raihan.smartgrowth.data.dto.InsertNewChildDto
import id.co.raihan.smartgrowth.data.model.AllChild
import id.co.raihan.smartgrowth.data.model.ChildMeasure
import id.co.raihan.smartgrowth.data.model.ChildWithMeasured
import id.co.raihan.smartgrowth.data.model.CountChildMeasure
import id.co.raihan.smartgrowth.data.model.InsertNewChildren
import id.co.raihan.smartgrowth.data.model.ListMeasure
import id.co.raihan.smartgrowth.data.model.NewMeasure
import id.co.raihan.smartgrowth.data.model.ProfileChild
import id.co.raihan.smartgrowth.data.model.UpdateProfileChild
import id.co.raihan.smartgrowth.data.model.insertRekomendasiAi
import id.co.raihan.smartgrowth.data.model.resultRekomendasiAi
import id.co.raihan.smartgrowth.data.supabase.ChildService
import id.co.raihan.smartgrowth.data.utils.calculateAgeFromBirthToMeasure
import id.co.raihan.smartgrowth.data.utils.calculateAgeInMonths
import id.co.raihan.smartgrowth.ui.common.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class ChildViewModel(
    private val childService: ChildService = ChildService()
) : ViewModel() {

    private val _allChildState = MutableStateFlow<UiState<List<AllChild>>>(UiState.Empty)
    val allChildState: StateFlow<UiState<List<AllChild>>> = _allChildState

    private val _insertNewMeasureState = MutableStateFlow<UiState<String>>(UiState.Empty)
    val insertNewMeasureState: StateFlow<UiState<String>> = _insertNewMeasureState

    private val _countChildMeasrueState =
        MutableStateFlow<UiState<CountChildMeasure>>(UiState.Empty)
    val countChildMeasureState: StateFlow<UiState<CountChildMeasure>> = _countChildMeasrueState

    private val _allChilWithMeasuredState =
        MutableStateFlow<UiState<List<ListMeasure>>>(UiState.Empty)
    val allListMeasureState: StateFlow<UiState<List<ListMeasure>>> =
        _allChilWithMeasuredState

    private val _insertNewChildState = MutableStateFlow<UiState<String>>(UiState.Empty)
    val insertNewChildState: StateFlow<UiState<String>> = _insertNewChildState

    private val _childWithMeasureState = MutableStateFlow<UiState<ChildWithMeasured>>(UiState.Empty)
    val childWithMeasureState: StateFlow<UiState<ChildWithMeasured>> = _childWithMeasureState

    private val _childId = MutableStateFlow<UiState<ProfileChild>>(UiState.Empty)
    val childId: StateFlow<UiState<ProfileChild>> = _childId

    private val _updateChildId = MutableStateFlow<UiState<String>>(UiState.Empty)
    val updateChildId: StateFlow<UiState<String>> = _updateChildId

    private val _rekomenadisiAi = MutableStateFlow<UiState<resultRekomendasiAi>>(UiState.Empty)
    val rekomendasiAiState: StateFlow<UiState<resultRekomendasiAi>> = _rekomenadisiAi


    private var rawChild: ChildWithMeasureDto? = null

    /**
     * @param parentId diisi layar Parent agar query dibatasi ke anak sendiri.
     * Layar Kader mengirim null dan tetap melihat semua anak.
     */
    fun getAllChild(parentId: String? = null) {
        _allChildState.value = UiState.Loading
        viewModelScope.launch {
            val response = childService.getAllChild(parentId)
            response.onSuccess { list ->
                val response = list.sortedByDescending { it.id }.map { child ->
                    AllChild(
                        id = child.id,
                        name = child.name.lowercase().replaceFirstChar { it.uppercase() },
                        nik = child.nik ?: "",
                        parentName = child.parent?.name
                            ?.trim()
                            ?.takeIf { it.isNotBlank() }
                    )
                }
                if (response.isEmpty()) {
                    Log.d("UserViewModel", "Data children Kosong")
                    _allChildState.value = UiState.Empty
                } else {
                    Log.d("UserViewModel", "Get all children sukses: ${response.size} data")
                    _allChildState.value = UiState.Success(response)
                }
            }.onFailure {
                Log.d("UserViewModel", "Get all children GAGAL: $it")
                _allChildState.value = UiState.Error("Gagal mendapatkan mengambil data")
            }
        }
    }


    fun getCountChildMeasure(parentId: String? = null) {
        viewModelScope.launch {
            val response = childService.getCountChildWithMeasure(parentId)
            response.onSuccess { child ->
                val countChild = child.size
                val countMeasure = child.flatMap { it.measurements ?: emptyList() }.size
                val count = CountChildMeasure(
                    countChild = countChild,
                    countMeasure = countMeasure
                )
                Log.d("UserViewModel", "Get count child & measure sukses: $count")
                _countChildMeasrueState.value = UiState.Success(count)
            }.onFailure {
                Log.d(
                    "UserViewModel-[getCountChildMeasure]",
                    "Get count child & measure GAGAL: $it"
                )
                _countChildMeasrueState.value =
                    UiState.Error("Gagal mendapatkan data Jumlah anak dan pengukuran")
            }
        }
    }

    fun getChildById(id: Int) {
        viewModelScope.launch {
            _childId.value = UiState.Loading
            val response = childService.getChildById(id)
            response.onSuccess { child ->
                val setChild = ProfileChild(
                    id = child.id,
                    name = child.name,
                    nik = child.nik.orEmpty(),
                    gender = child.gender,
                    birth = child.birth,
                    heightCm = child.heightCm ?: 0.0,
                    weightKg = child.weightKg ?: 0.0,
                    headCm = child.headCm ?: 0.0,
                    validationStatus = child.validationStatus
                )
                Log.d("UserViewModel", "Get child by Id sukses: $id")
                _childId.value = UiState.Success(setChild)
            }.onFailure {
                Log.d("UserViewModel", "Get child by Id GAGAL: $it")
                _childId.value = UiState.Error("Gagal mengambil data child")
            }
        }
    }

    fun getChildWithMeasure(id: Int) {
        _childWithMeasureState.value = UiState.Loading
        viewModelScope.launch {
            val response = childService.getChildWithMeasureById(id)
            response.onSuccess { data ->
                rawChild = data

                val measures = data.measurements.orEmpty()

                if (measures.isEmpty()) {
                    _childWithMeasureState.value = UiState.Empty
                    return@onSuccess
                }

                val latestMeasure = measures.maxByOrNull { it.measuredAt }

                if (latestMeasure == null) {
                    _childWithMeasureState.value = UiState.Empty
                    return@onSuccess
                }

                val ageResult = calculateAgeFromBirthToMeasure(
                    birth = data.birth,
                    measuredAt = latestMeasure.measuredAt
                )

                val history = measures
                    .sortedBy { it.measuredAt }
                    .map { measure ->
                        ChildMeasure(
                            id = measure.id,
                            measuredAt = measure.measuredAt,
                            heightCm = measure.heightCm ?: 0.0,
                            weightKg = measure.weightKg ?: 0.0,
                            armCm = measure.armCm ?: 0.0,
                            headCm = measure.headCm ?: 0.0,
                            ageMonths = calculateAgeInMonths(
                                birth = data.birth,
                                measuredAt = measure.measuredAt
                            )
                        )
                    }

                val response = ChildWithMeasured(
                    id = data.id,
                    name = data.name,
                    gender = data.gender,
                    ageResult = ageResult,
                    measurement = ChildMeasure(
                        id = latestMeasure.id,
                        measuredAt = latestMeasure.measuredAt,
                        heightCm = latestMeasure.heightCm ?: 0.0,
                        weightKg = latestMeasure.weightKg ?: 0.0,
                        armCm = latestMeasure.armCm ?: 0.0,
                        headCm = latestMeasure.headCm ?: 0.0,
                        ageMonths = calculateAgeInMonths(
                            birth = data.birth,
                            measuredAt = latestMeasure.measuredAt
                        )
                    ),
                    measurements = history
                )
                Log.d("UserViewModel", "Get child with measure sukses: ${data.id}")
                _childWithMeasureState.value = UiState.Success(response)
            }.onFailure {
                Log.d("UserViewModel", "Get child with measure GAGAL: $it")
                _childWithMeasureState.value = UiState.Error("Gagal mendapatkan data")
            }
        }
    }

    fun getAllChildMeasure(parentId: String? = null) {
        _allChilWithMeasuredState.value = UiState.Loading
        viewModelScope.launch {
            val response = childService.getListMeasure(parentId)
            response.onSuccess {
                val allMeasure = it.flatMap { children ->
                    children.measurements?.map { measure ->
                        val ageResult = calculateAgeFromBirthToMeasure(
                            birth = children.birth,
                            measuredAt = measure.measuredAt
                        )
                        ListMeasure(
                            childrenId = children.id,
                            name = children.name.lowercase().replaceFirstChar { it.uppercase() },
                            gender = children.gender,
                            measureId = measure.id,
                            measuredAt = measure.measuredAt,
                            ageResult = ageResult,
                            heightCm = measure.heightCm,
                            weightKg = measure.weightKg,
                            armCm = measure.armCm,
                            headCm = measure.headCm
                        )
                    } ?: emptyList()
                }.sortedByDescending { it.measuredAt }
                Log.d("UserViewModel", "Get All Children with measure Sukses: ${allMeasure.size} data")
                if (allMeasure.isEmpty()) {
                    _allChilWithMeasuredState.value = UiState.Empty
                } else {
                    _allChilWithMeasuredState.value = UiState.Success(allMeasure)
                }
            }.onFailure {
                Log.d("UserViewModel", "Get All Children with measure Gagal: $it")
                _allChilWithMeasuredState.value = UiState.Error("Gagal mendapatkan data")
            }
        }
    }

    fun insertNewMeasure(measure: NewMeasure) {
        if (
            measure.heightCm == null ||
            measure.weightKg == null ||
            measure.armCm == null ||
            measure.headCm == null
        ) {
            _insertNewMeasureState.value =
                UiState.Error("Data pengukuran tidak lengkap")
            return
        }
        Log.d("ChildViewModel", "Menyimpan pengukuran")
        _insertNewMeasureState.value = UiState.Loading
        viewModelScope.launch {
            val response = childService.insertNewMeasureChild(measure)
            response.onSuccess {
                Log.d("ChildViewModel", "Insert new measure sukses")
                _insertNewMeasureState.value = UiState.Success("Insert new measure sukses")
            }.onFailure {
                Log.d("ChildViewModel", "Insert new measure GAGAL: $it")
                _insertNewMeasureState.value = UiState.Error("Gagal insert data")
            }
        }
    }

    fun insertNewChildUser(child: InsertNewChildren) {
        _insertNewChildState.value = UiState.Loading
        viewModelScope.launch {
            val setChild = InsertNewChildDto(
                userId = child.userId,
                name = child.name,
                childNo = child.childNo,
                nik = child.nik,
                gender = child.gender,
                birth = child.birth,
                heightCm = child.heightCm,
                weightKg = child.weightKg,
                headCm = child.headCm
            )
            val response = childService.insertNewChildUser(setChild)
            response.onSuccess {
                Log.d("ChildViewModel", "Insert new child sukses")
                _insertNewChildState.value = UiState.Success("Insert new child sukses")
            }.onFailure {
                Log.d("ChildViewModel", "Insert new child GAGAL: $it")
                _insertNewChildState.value = UiState.Error("Gagal insert data")
            }
        }
    }


    fun updateChild(child: UpdateProfileChild) {
        _updateChildId.value = UiState.Loading
        viewModelScope.launch {
            val response = childService.updateChild(child)
            response.onSuccess { child ->
                Log.d("ChildViewModel", "Update profile children sukses: ${child.id}")
                getChildById(child.id)
                _updateChildId.value = UiState.Success("Update profile children sukses")
            }.onFailure {
                Log.d("ChildViewModel", "Update profil children GAGAL: $it")
                _updateChildId.value = UiState.Error("Gagal update profil")
            }
        }
    }

    fun getRekomendasiAi(insert: insertRekomendasiAi){
        _rekomenadisiAi.value = UiState.Loading
        viewModelScope.launch {
            val setInsert = InsertMeasureAiDto(
                sex = insert.sex,
                age = insert.age,
                height = insert.height,
                weight = insert.weight
            )
            val response = childService.recommendationAi(setInsert)
            response.onSuccess { data ->
                val result = resultRekomendasiAi(
                    ttAge = data.diagnosis.heightPerAge,
                    bbAge = data.diagnosis.weightPerAge,
                    bbTt = data.diagnosis.heightPerWeight,
                    desc = data.desc
                )
                Log.d("ChildViewModel", "Get Rekomendasi Ai by Measure sukses: $result")
                _rekomenadisiAi.value = UiState.Success(result)
            }.onFailure {
                Log.d("ChildViewModel", "Get Rekomendasi Ai by Measure GAGAL: $it")
                _rekomenadisiAi.value = UiState.Error("Rekomendasi AI belum terhubung. Coba lagi nanti.")
            }
        }
    }


}


//    filter bulan tahun next

//    fun childMeasureMonthYearFilter(month: String, year: String) {
//        val child = rawChild
//        if (child == null) {
//            _childWithMeasureState.value = UiState.Empty
//            return
//        }
//
//        val filteredMeasures = child.measurements
//            ?.filter { measure ->
//                val date = measure.measuredAt ?: return@filter false
//
//                val measureYear = date.substring(0, 4)
//                val measureMonth = date.substring(5, 7)
//
//                measureYear == year && measureMonth == month
//            }
//            ?: emptyList()
//
//        if (filteredMeasures.isEmpty()) {
//            _childWithMeasureState.value = UiState.Empty
//            return
//        }
//
//        val latestMeasure = filteredMeasures
//            .maxByOrNull { it.measuredAt }
//
//        if (latestMeasure == null) {
//            _childWithMeasureState.value = UiState.Empty
//            return
//        }
//
//        val ageResult = calculateAgeFromBirthToMeasure(
//            birth = child.birth,
//            measuredAt = latestMeasure.measuredAt
//        )
//
//        _childWithMeasureState.value = UiState.Success(
//            ChildWithMeasured(
//                id = child.id,
//                name = child.name,
//                ageResult = ageResult,
//                measurement = ChildMeasure(
//                    id = latestMeasure.id,
//                    measuredAt = latestMeasure.measuredAt,
//                    heightCm = latestMeasure.heightCm ?: 0.0,
//                    weightKg = latestMeasure.weightKg ?: 0.0,
//                    armCm = latestMeasure.armCm ?: 0.0,
//                    headCm = latestMeasure.headCm ?: 0.0
//                )
//            )
//        )
//
//    }
