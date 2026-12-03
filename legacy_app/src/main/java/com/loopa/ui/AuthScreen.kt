package com.loopa.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.loopa.ui.theme.SlabInk
import com.loopa.ui.theme.SlabLime
import com.loopa.ui.theme.SlabLilac
import com.loopa.ui.theme.SlabOrange
import com.loopa.ui.theme.SlabPaper
import com.loopa.viewmodel.AuthUiState
import com.loopa.viewmodel.AuthViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Authentic Lumen OS 2 Lock Screen Auth Experience for Loopa
 * Zero faux depth: 0% gradients, 0% blur, 0% drop-shadows.
 * 3 distinct construction paper bands:
 * - Top Orange Band (#FF6A2B) with bleeding giant hour numeral
 * - Middle Lilac Band (#C8B8FF) with bleeding giant minute numeral
 * - Bottom Lime Slab (#DFFF5E) with 30dp top radii, grab bar, and push-to-reveal auth
 */
@Composable
fun AuthScreen(viewModel: AuthViewModel, onAuthSuccess: () -> Unit, onGuestClick: () -> Unit) {
    val uiState by viewModel.uiState.collectAsState()

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isSignUp by remember { mutableStateOf(false) }
    var isSlabRevealed by remember { mutableStateOf(false) }

    // Live Clock values
    val now = remember { Calendar.getInstance() }
    val hourStr = remember { SimpleDateFormat("HH", Locale.getDefault()).format(now.time) }
    val minStr = remember { SimpleDateFormat("mm", Locale.getDefault()).format(now.time) }
    val dateStr = remember { SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(now.time) }

    LaunchedEffect(uiState) {
        if (uiState is AuthUiState.Success) onAuthSuccess()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SlabInk)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // ── 1. Top Orange Band: Bleeding Giant Hour Numeral ───────────────
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(if (isSlabRevealed) 0.6f else 1.1f)
                    .background(SlabOrange)
                    .padding(horizontal = 24.dp, vertical = 20.dp)
            ) {
                // Top status row
                Row(
                    modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "● loopa",
                        color = SlabInk,
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "Online · Cloud Synced",
                        color = SlabInk,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }

                // Giant Left-Bleeding Hour
                Text(
                    text = hourStr,
                    color = SlabInk,
                    fontWeight = FontWeight.Black,
                    fontSize = 140.sp,
                    lineHeight = 130.sp,
                    letterSpacing = (-6).sp,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = (-16).dp, y = 14.dp)
                )
            }

            // ── 2. Middle Lilac Band: Bleeding Giant Minute Numeral ────────────
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(if (isSlabRevealed) 0.6f else 1.1f)
                    .background(SlabLilac)
                    .padding(horizontal = 24.dp, vertical = 20.dp)
            ) {
                // Giant Right-Bleeding Minute
                Text(
                    text = minStr,
                    color = SlabInk,
                    fontWeight = FontWeight.Black,
                    fontSize = 140.sp,
                    lineHeight = 130.sp,
                    letterSpacing = (-6).sp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 16.dp, y = 14.dp)
                )
            }

            // ── 3. Bottom Lime Slab: 30dp Radii, Grab Bar & Auth Inputs ───────
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(if (isSlabRevealed) 2.2f else 1.0f)
                    .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                    .background(SlabLime)
                    .border(2.dp, SlabInk, RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                    .clickable { isSlabRevealed = true }
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        // Grab bar
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .width(56.dp)
                                .height(5.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(SlabInk)
                        )

                        Spacer(Modifier.height(14.dp))

                        // Header Info Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = dateStr,
                                    color = SlabInk,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 22.sp
                                )
                                Text(
                                    text = "22° Sunny · Curating your universe",
                                    color = SlabInk.copy(alpha = 0.7f),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SlabInk)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "CLOUD SYNCED",
                                    color = SlabLime,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        // Revealed Auth Form
                        AnimatedVisibility(visible = isSlabRevealed) {
                            Column(modifier = Modifier.padding(top = 16.dp)) {
                                // Email field
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(SlabInk)
                                        .border(2.dp, SlabInk, RoundedCornerShape(16.dp))
                                        .padding(horizontal = 16.dp, vertical = 4.dp)
                                ) {
                                    TextField(
                                        value = email,
                                        onValueChange = { email = it },
                                        placeholder = {
                                            Text(
                                                "Enter your email",
                                                color = SlabPaper.copy(alpha = 0.5f),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        },
                                        colors = TextFieldDefaults.colors(
                                            focusedContainerColor = Color.Transparent,
                                            unfocusedContainerColor = Color.Transparent,
                                            focusedTextColor = SlabPaper,
                                            unfocusedTextColor = SlabPaper,
                                            cursorColor = SlabLime,
                                            focusedIndicatorColor = Color.Transparent,
                                            unfocusedIndicatorColor = Color.Transparent
                                        ),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                Spacer(Modifier.height(10.dp))

                                // Password field
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(SlabInk)
                                        .border(2.dp, SlabInk, RoundedCornerShape(16.dp))
                                        .padding(horizontal = 16.dp, vertical = 4.dp)
                                ) {
                                    TextField(
                                        value = password,
                                        onValueChange = { password = it },
                                        placeholder = {
                                            Text(
                                                "Enter your password",
                                                color = SlabPaper.copy(alpha = 0.5f),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        },
                                        visualTransformation = PasswordVisualTransformation(),
                                        colors = TextFieldDefaults.colors(
                                            focusedContainerColor = Color.Transparent,
                                            unfocusedContainerColor = Color.Transparent,
                                            focusedTextColor = SlabPaper,
                                            unfocusedTextColor = SlabPaper,
                                            cursorColor = SlabLime,
                                            focusedIndicatorColor = Color.Transparent,
                                            unfocusedIndicatorColor = Color.Transparent
                                        ),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                if (uiState is AuthUiState.Error) {
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = (uiState as AuthUiState.Error).message,
                                        color = Color(0xFFFF3333),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }

                                Spacer(Modifier.height(14.dp))

                                // Action Buttons
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Sign In / Create
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(SlabInk)
                                            .clickable {
                                                val trimmed = email.trim()
                                                if (isSignUp) viewModel.signUpWithEmail(trimmed, password)
                                                else viewModel.signInWithEmail(trimmed, password)
                                            }
                                            .padding(vertical = 14.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (isSignUp) "Create" else "Sign In",
                                            color = SlabPaper,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 13.sp
                                        )
                                    }

                                    // Toggle mode
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .border(2.dp, SlabInk, RoundedCornerShape(16.dp))
                                            .clickable { isSignUp = !isSignUp }
                                            .padding(vertical = 14.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (isSignUp) "Sign In Mode" else "New Account",
                                            color = SlabInk,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 13.sp
                                        )
                                    }

                                    // Guest button
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(SlabInk.copy(alpha = 0.15f))
                                            .clickable { onGuestClick() }
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Guest",
                                            color = SlabInk,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Push indicator (visible when collapsed)
                    if (!isSlabRevealed) {
                        Text(
                            text = "↑ PUSH THIS SLAB UP TO SIGN IN / ENTER",
                            color = SlabInk,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            letterSpacing = 1.sp,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(bottom = 8.dp)
                        )
                    }
                }
            }
        }
    }
}
