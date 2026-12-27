package com.barber.salon

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth

class LoginActivity : ComponentActivity() {

    private val auth by lazy { FirebaseAuth.getInstance() }

    // معرّف صاحب الصالون (صلاح العبدالله) المعتمد
    private val OWNER_UID = "AqWQ6YJeSXaeWRx0FEIiy1V6Hx03"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color(0xFF0F172A) // خلفية كحلية داكنة فخمة
            ) {
                LoginScreen(
                    onLoginClick = { email, password, onResult ->
                        val cleanEmail = email.trim()
                        val cleanPassword = password.trim()
                        
                        if (cleanEmail.isEmpty() || cleanPassword.isEmpty()) {
                            onResult(false, "يرجى إدخال البريد الإلكتروني وكلمة المرور")
                            return@LoginScreen
                        }

                        auth.signInWithEmailAndPassword(cleanEmail, cleanPassword)
                            .addOnSuccessListener { authResult ->
                                val user = authResult.user
                                if (user != null && user.uid == OWNER_UID) {
                                    navigateToMain()
                                } else {
                                    onResult(false, "هذا الحساب غير مخول لإدارة صالون صلاح العبدالله")
                                    auth.signOut()
                                }
                            }
                            .addOnFailureListener { exception ->
                                // عرض تفاصيل الخطأ القادمة من Firebase لتحديد المشكلة بدقة
                                val errorDetail = exception.localizedMessage ?: "خطأ غير معروف"
                                onResult(false, "تعذر الدخول: $errorDetail")
                            }
                    }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // التحقق مما إذا كان صاحب الصالون مسجل الدخول مسبقاً للانتقال فوراً دون طلب كلمة المرور كل مرة
        val currentUser = auth.currentUser
        if (currentUser != null && currentUser.uid == OWNER_UID) {
            navigateToMain()
        }
    }

    private fun navigateToMain() {
        val intent = Intent(this, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
}

@Composable
fun LoginScreen(
    onLoginClick: (String, String, (Boolean, String?) -> Unit) -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val focusManager = LocalFocusManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // أيقونة المقص وشعار الصالون
        Box(
            modifier = Modifier
                .size(84.dp)
                .background(Color(0xFFF59E0B), RoundedCornerShape(42.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "✂️",
                fontSize = 40.sp
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "محل صلاح العبدالله للحلاقة",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Text(
            text = "تسجيل دخول صاحب الصالون",
            color = Color(0xFFF59E0B),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 4.dp)
        )

        Spacer(modifier = Modifier.height(32.dp))

        // حقل البريد الإلكتروني
        OutlinedTextField(
            value = email,
            onValueChange = { 
                email = it
                errorMessage = null
            },
            label = { Text("البريد الإلكتروني") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next
            ),
            keyboardActions = KeyboardActions(
                onNext = { focusManager.moveFocus(FocusDirection.Down) }
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = Color(0xFFF59E0B),
                unfocusedBorderColor = Color(0xFF334155),
                focusedLabelColor = Color(0xFFF59E0B),
                unfocusedLabelColor = Color(0xFF94A3B8)
            ),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // حقل كلمة المرور
        OutlinedTextField(
            value = password,
            onValueChange = { 
                password = it
                errorMessage = null
            },
            label = { Text("كلمة المرور") },
            singleLine = true,
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Text(
                        text = if (passwordVisible) "👁️" else "🙈",
                        fontSize = 16.sp
                    )
                }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = { 
                    focusManager.clearFocus()
                    if (!isLoading) {
                        isLoading = true
                        onLoginClick(email, password) { success, error ->
                            isLoading = false
                            if (!success) {
                                errorMessage = error
                            }
                        }
                    }
                }
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = Color(0xFFF59E0B),
                unfocusedBorderColor = Color(0xFF334155),
                focusedLabelColor = Color(0xFFF59E0B),
                unfocusedLabelColor = Color(0xFF94A3B8)
            ),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        // تنبيه الخطأ في حال وجوده
        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Surface(
                color = Color(0x33EF4444),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = errorMessage!!,
                    color = Color(0xFFFCA5A5),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // زر الدخول
        Button(
            onClick = {
                focusManager.clearFocus()
                isLoading = true
                onLoginClick(email, password) { success, error ->
                    isLoading = false
                    if (!success) {
                        errorMessage = error
                    }
                }
            },
            enabled = !isLoading,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFF59E0B),
                contentColor = Color(0xFF0F172A),
                disabledContainerColor = Color(0xFFB45309)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    color = Color(0xFF0F172A),
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.5.dp
                )
            } else {
                Text(
                    text = "تسجيل الدخول",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
