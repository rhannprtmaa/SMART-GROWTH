package id.co.raihan.smartgrowth.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.co.raihan.smartgrowth.data.dto.InsertUserDto
import id.co.raihan.smartgrowth.data.model.InsertUser
import id.co.raihan.smartgrowth.data.supabase.AuthService
import id.co.raihan.smartgrowth.data.supabase.UserService
import id.co.raihan.smartgrowth.data.utils.PasswordRules
import id.co.raihan.smartgrowth.ui.common.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AuthViewModel(
    private val authService: AuthService = AuthService(),
    private val userService: UserService = UserService()
) : ViewModel() {

    private val _loginState = MutableStateFlow<UiState<String>>(UiState.Empty)
    val loginState: StateFlow<UiState<String>> = _loginState

    private val _registerState = MutableStateFlow<UiState<String>>(UiState.Empty)
    val registerState: StateFlow<UiState<String>> = _registerState

    private val _logoutState = MutableStateFlow<UiState<String>>(UiState.Empty)
    val logoutState: StateFlow<UiState<String>> = _logoutState

    private val _forgotPasswordState = MutableStateFlow<UiState<String>>(UiState.Empty)
    val forgotPasswordState: StateFlow<UiState<String>> = _forgotPasswordState

    private val _changePasswordState = MutableStateFlow<UiState<String>>(UiState.Empty)
    val changePasswordState: StateFlow<UiState<String>> = _changePasswordState

    private val _isCheckingSession = MutableStateFlow(true)
    val isCheckingSession = _isCheckingSession.asStateFlow()

    private val _isLoggedIn = MutableStateFlow(false)
    val isLoggedIn = _isLoggedIn.asStateFlow()

    private val _mustChangePassword = MutableStateFlow(false)
    val mustChangePassword = _mustChangePassword.asStateFlow()

    private val _userRole = MutableStateFlow<String?>(null)
    val userRole = _userRole.asStateFlow()

    private val _userId = MutableStateFlow<String>("")
    val useId = _userId.asStateFlow()

    init {
        viewModelScope.launch {
            val loggedIn = authService.restoreSession()
            if (loggedIn) {
                loadUserRole()
            } else {
                _isLoggedIn.value = false
                _isCheckingSession.value = false
            }
        }
    }

    private suspend fun loadUserRole() {
        val result = userService.getUserRole()
        result.onSuccess { user ->
            Log.d("AuthViewModel", "Role user = ${user.role}")
            _userRole.value = user.role
            _userId.value = user.id_users
            _mustChangePassword.value = authService.isPasswordChangeRequired()
            _isLoggedIn.value = true
        }.onFailure {
            Log.e("AuthViewModel", "Gagal ambil role", it)
            _isLoggedIn.value = false
            _userRole.value = null
            _mustChangePassword.value = false
            authService.logout()
        }
        _isCheckingSession.value = false
    }

    private fun resolveEmail(input: String): String {
        val value = input.trim()

        return if (value.contains("@")) {
            value
        } else {
            "$value@bontoulu.com"
        }
    }

    fun login(inputEmailOrUsername: String, password: String) {
        _loginState.value = UiState.Loading
        viewModelScope.launch {
            if (inputEmailOrUsername.isBlank()) {
                _loginState.value = UiState.Error("Username atau Email wajib diisi")
                return@launch
            }

            if (password.isBlank()) {
                _loginState.value = UiState.Error("Password wajib diisi")
                return@launch
            }

            val emailOrUsername = resolveEmail(inputEmailOrUsername)

            val response = authService.login(emailOrUsername, password)
            response.onSuccess {
                Log.d("Login", "Login berhasil")
                loadUserRole()
                _isLoggedIn.value = true
                _loginState.value = UiState.Success("Login Berhasil")
            }.onFailure { error ->
                val errorMessage = error.message ?: "Gagal login. Silakan coba lagi."
                Log.e("LOGIN_ERROR", "Login gagal: $errorMessage")

                _isLoggedIn.value = false
                _loginState.value = UiState.Error(errorMessage)
            }
        }
    }

    fun forgotPassword(email: String){
        _forgotPasswordState.value = UiState.Loading
        viewModelScope.launch {
            if (email.isBlank()) {
                _forgotPasswordState.value = UiState.Error("Email wajib diisi")
                return@launch
            }
            val response = authService.forgotPassword(email)
            response.onSuccess {
                Log.d("ForgotPassword", "Forgot Password berhasil")
                _forgotPasswordState.value = UiState.Success("Kirim OTP Berhasil")
            }.onFailure {
                Log.e("ForgotPassword", "Forgot Password gagal", it)
                _forgotPasswordState.value = UiState.Error("Kirim OTP Gagal")
            }
        }
    }

    fun changePassword(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String
    ) {
        val validation = PasswordRules.errorMessage(
            currentPassword = currentPassword,
            newPassword = newPassword,
            confirmPassword = confirmPassword
        )

        if (validation != null) {
            _changePasswordState.value = UiState.Error(validation)
            return
        }

        _changePasswordState.value = UiState.Loading
        viewModelScope.launch {
            authService.changePassword(currentPassword, newPassword)
                .onSuccess {
                    Log.d("ChangePassword", "Ubah password berhasil")
                    _mustChangePassword.value = false
                    _changePasswordState.value = UiState.Success("Password berhasil diubah")
                }
                .onFailure {
                    Log.e("ChangePassword", "Ubah password gagal", it)
                    _changePasswordState.value = UiState.Error(
                        it.message ?: "Gagal mengubah password"
                    )
                }
        }
    }

    fun resetLoginState() {
        _loginState.value = UiState.Empty
    }

    fun resetForgotPasswordState() {
        _forgotPasswordState.value = UiState.Empty
    }

    fun resetChangePasswordState() {
        _changePasswordState.value = UiState.Empty
    }

    fun logout() {
        viewModelScope.launch {
            authService.logout()
            _userRole.value = null
            _mustChangePassword.value = false
            _isLoggedIn.value = false
            Log.d("Logout", "Logout berhasil : ${_isLoggedIn.value}")
        }
    }

    fun createNewAccount(
        user: InsertUser
    ) {
        _registerState.value = UiState.Loading

        viewModelScope.launch {

            if (user.email.isBlank()) {
                _registerState.value = UiState.Error("Email wajib diisi")
                return@launch
            }

            if (user.password.length < 6) {
                _registerState.value = UiState.Error("Password minimal 6 karakter")
                return@launch
            }
            if (user.password != user.confirmPassword) {
                _registerState.value = UiState.Error("Password tidak sama")
                return@launch
            }

            if (
                user.name.isNullOrBlank() ||
                user.nik.isNullOrBlank() ||
                user.phone.isNullOrBlank() ||
                user.address.isNullOrBlank()
            ) {
                _registerState.value =
                    UiState.Error("Semua data user wajib diisi")
                return@launch
            }
            val setUser = InsertUserDto(
                name = user.name,
                fatherName = user.fatherName.orEmpty(),
                nik = user.nik,
                kk = user.kk.orEmpty(),
                email = user.email,
                password = user.password,
                phone = user.phone,
                address = user.address
                    .lowercase()
                    .replaceFirstChar { it.uppercase() },
                isExampleEmail = false,
                isWhitoutNik = false
            )

            val responseUser = userService.createNewUser(setUser)
            responseUser.onSuccess {
                _registerState.value = UiState.Success("Buat Akun User Berhasil")
                Log.d("CreateAccount", "Buat Akun user berhasil")
            }.onFailure { error ->
                Log.e(
                    "CreateAccount",
                    "Gagal membuat akun (${error.javaClass.simpleName})"
                )
                _registerState.value = UiState.Error(
                    error.message ?: "Gagal membuat akun. Silakan coba lagi."
                )
            }
        }
    }

    fun resetRegisterState() {
        _registerState.value = UiState.Empty
    }


}

