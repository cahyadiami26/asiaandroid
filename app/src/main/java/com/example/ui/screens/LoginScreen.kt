package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.HrisApplication
import com.example.R
import com.example.core.ui.components.CardSurface
import com.example.core.ui.components.PrimaryButton
import com.example.data.api.model.GoogleLoginRequest
import com.example.data.api.model.LoginRequest
import com.example.data.auth.GoogleAuthHelper
import com.example.data.auth.GoogleAuthHelper.findActivity
import com.example.data.auth.GoogleIdTokenResult
import com.example.data.repo.Resource
import com.example.ui.theme.Bg
import com.example.ui.theme.ButtonCornerShape
import com.example.ui.theme.Ink
import com.example.ui.theme.Ink2
import com.example.ui.theme.InputCornerShape
import com.example.ui.theme.Line
import com.example.ui.theme.LineStrong
import com.example.ui.theme.Muted
import com.example.ui.theme.Muted2
import com.example.ui.theme.Navy900
import com.example.ui.theme.Rose600
import com.example.ui.theme.Teal500
import com.example.ui.theme.Teal600
import com.example.ui.theme.Teal700
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as HrisApplication
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isPasswordVisible by remember { mutableStateOf(false) }

    var isLoading by remember { mutableStateOf(false) }
    var isGoogleLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var canRetryGoogle by remember { mutableStateOf(false) }
    val isAnyLoading = isLoading || isGoogleLoading

    val handleLogin: (String, String) -> Unit = { idInput, pwdInput ->
        if (idInput.isBlank()) {
            errorMessage = "Email, NIK, atau Username wajib diisi."
            canRetryGoogle = false
        } else if (pwdInput.isBlank()) {
            errorMessage = "Kata sandi wajib diisi."
            canRetryGoogle = false
        } else {
            isLoading = true
            errorMessage = null
            canRetryGoogle = false
            scope.launch {
                val res = app.repository.login(
                    LoginRequest(
                        identifier = idInput.trim(),
                        password = pwdInput,
                        deviceName = GoogleAuthHelper.getDeviceName(),
                        appVersion = BuildConfig.VERSION_NAME
                    )
                )
                isLoading = false
                when (res) {
                    is Resource.Success -> {
                        Toast.makeText(context, "Selamat datang, ${res.data.fullName}", Toast.LENGTH_SHORT).show()
                        onLoginSuccess()
                    }
                    is Resource.Error -> {
                        errorMessage = res.message
                    }
                }
            }
        }
    }

    val handleGoogleLogin: () -> Unit = {
        val activity = context.findActivity()
        if (activity == null) {
            errorMessage = "Tidak dapat membuka dialog login Google. Silakan coba lagi."
            canRetryGoogle = false
        } else {
            focusManager.clearFocus()
            isGoogleLoading = true
            errorMessage = null
            canRetryGoogle = false
            scope.launch {
                when (val tokenResult = GoogleAuthHelper.requestGoogleIdToken(activity)) {
                    is GoogleIdTokenResult.Cancelled -> {
                        // User cancelled account chooser; do not show an error
                    }
                    is GoogleIdTokenResult.NotConfigured -> {
                        val msg = "Login Google belum dikonfigurasi. Atur GOOGLE_WEB_CLIENT_ID di file .env / panel Secrets atau masuk dengan kata sandi."
                        errorMessage = msg
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                    is GoogleIdTokenResult.Error -> {
                        errorMessage = tokenResult.message
                        Toast.makeText(context, tokenResult.message, Toast.LENGTH_LONG).show()
                    }
                    is GoogleIdTokenResult.Success -> {
                        val res = app.repository.loginWithGoogle(
                            GoogleLoginRequest(
                                idToken = tokenResult.idToken,
                                deviceName = GoogleAuthHelper.getDeviceName(),
                                platform = "android",
                                appVersion = BuildConfig.VERSION_NAME
                            )
                        )
                        when (res) {
                            is Resource.Success -> {
                                Toast.makeText(context, "Selamat datang, ${res.data.fullName}", Toast.LENGTH_SHORT).show()
                                isGoogleLoading = false
                                onLoginSuccess()
                                return@launch
                            }
                            is Resource.Error -> {
                                errorMessage = res.message
                                canRetryGoogle = res.code == "GOOGLE_VERIFICATION_UNAVAILABLE" || res.code == "NETWORK_ERROR"
                                Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }
                isGoogleLoading = false
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 480.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(24.dp))

        // Branding Logo
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.White)
                .border(1.dp, Line, RoundedCornerShape(20.dp))
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.logo_aspara),
                contentDescription = "Logo HRIS Asia Raya",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "HRIS Asia Raya",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = Navy900,
            letterSpacing = (-0.5).sp
        )
        Text(
            text = "Silakan masuk dengan akun karyawan Anda",
            fontSize = 13.sp,
            color = Muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Main Login Card
        CardSurface(modifier = Modifier.fillMaxWidth()) {
            // Identifier Input
            Text(
                text = "Email / NIK / Username",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = Ink2,
                modifier = Modifier.padding(bottom = 6.dp)
            )
            OutlinedTextField(
                value = identifier,
                onValueChange = {
                    identifier = it
                    errorMessage = null
                },
                placeholder = { Text("Email, NIK, atau username", fontSize = 14.sp, color = Muted2) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                shape = InputCornerShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Teal500,
                    unfocusedBorderColor = LineStrong,
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedTextColor = Ink,
                    unfocusedTextColor = Ink
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("identifier_input")
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Password Input
            Text(
                text = "Kata Sandi",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = Ink2,
                modifier = Modifier.padding(bottom = 6.dp)
            )
            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    errorMessage = null
                },
                placeholder = { Text("Masukkan kata sandi", fontSize = 14.sp, color = Muted2) },
                singleLine = true,
                visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    focusManager.clearFocus()
                    handleLogin(identifier, password)
                }),
                trailingIcon = {
                    IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                        Icon(
                            imageVector = if (isPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (isPasswordVisible) "Sembunyikan sandi" else "Tampilkan sandi",
                            tint = Muted
                        )
                    }
                },
                shape = InputCornerShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Teal500,
                    unfocusedBorderColor = LineStrong,
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedTextColor = Ink,
                    unfocusedTextColor = Ink
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("password_input")
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Submit Button
            PrimaryButton(
                text = "Masuk",
                onClick = {
                    focusManager.clearFocus()
                    handleLogin(identifier, password)
                },
                enabled = !isGoogleLoading,
                isLoading = isLoading,
                modifier = Modifier.testTag("login_button")
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Divider
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = Line)
                Text(
                    text = "atau",
                    fontSize = 12.sp,
                    color = Muted,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = Line)
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Google Sign-In Button
            OutlinedButton(
                onClick = handleGoogleLogin,
                enabled = !isAnyLoading,
                shape = ButtonCornerShape,
                border = BorderStroke(1.dp, LineStrong),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.White,
                    contentColor = Ink,
                    disabledContainerColor = Color.White.copy(alpha = 0.7f),
                    disabledContentColor = Muted
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("google_login_button")
            ) {
                if (isGoogleLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Teal600,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Menghubungkan ke Google...",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Ink2
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_google_g),
                            contentDescription = "Ikon Google",
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Masuk dengan Google",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Ink
                        )
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Rose600.copy(alpha = 0.08f))
                        .border(1.dp, Rose600.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = errorMessage!!,
                        fontSize = 12.sp,
                        color = Rose600,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 17.sp
                    )
                    if (canRetryGoogle && !isAnyLoading) {
                        TextButton(
                            onClick = handleGoogleLogin,
                            modifier = Modifier.testTag("google_login_retry_button")
                        ) {
                            Text(
                                text = "Coba Lagi dengan Google",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Teal700
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.height(16.dp))

        // Version metadata
        Text(
            text = "HRIS v2.17.5 • Android App v1.0.0\nPT Asia Raya Group",
            fontSize = 11.sp,
            color = Muted,
            textAlign = TextAlign.Center,
            lineHeight = 16.sp
        )
        }
    }
}
