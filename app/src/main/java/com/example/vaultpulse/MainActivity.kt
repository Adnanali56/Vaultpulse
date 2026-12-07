package com.example.vaultpulse

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.delay

/*
 * ===================================================================
 *  QUICK GUIDE - where each feature lives (Ctrl+F the KEY PART number)
 * ===================================================================
 *  KEY PART 1  - Remember Me storage keys (VaultPulsePrefs)
 *  KEY PART 2  - Session persistence / sessionactive(): where the app opens
 *  KEY PART 3  - Navigation between all screens (NavHost)
 *  KEY PART 4  - Shared screen layout (logo + button in the same place)
 *  KEY PART 5  - Welcome page -> Sign In, or Market Dashboard if sessionactive()
 *  KEY PART 6  - About Us pop-up (aboutus() / close())
 *  KEY PART 7  - Sign In with Firebase (signIn())
 *  KEY PART 8  - Remember Me: saving the choice after a successful sign in
 *  KEY PART 9  - 3 failed attempts -> Forgot Password (signIn() != Success)
 *  KEY PART 10 - Remember Me checkbox, Forgot Password link, Create Account link
 *  KEY PART 11 - Password strength checks (uppercase, number, symbol)
 *  KEY PART 12 - Create Account with Firebase (createAccount())
 *  KEY PART 13 - Forgot Password: send reset email (forgotPassword())
 *  KEY PART 14 - Market Dashboard: greeting, auto-refresh countdown
 *  KEY PART 15 - Market Dashboard: All / Crypto / Forex tab filter
 *  KEY PART 16 - Logout (logout())
 * ===================================================================
 */

// ===================================================================
// KEY PART 1 - REMEMBER ME STORAGE KEYS
// The Remember Me choice and the email are saved on the phone in a small
// settings file (SharedPreferences). The password is NEVER saved by the app;
// Firebase keeps the signed-in session itself.
// ===================================================================
object VaultPulsePrefs {
    const val FILE_NAME = "vaultpulse_prefs"
    const val KEY_REMEMBER_ME = "remember_me"
    const val KEY_SAVED_EMAIL = "saved_email"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // ===================================================================
        // KEY PART 2 - SESSION PERSISTENCE / sessionactive()
        // This is how "Remember Me" keeps the user signed in between launches.
        // Firebase remembers the signed-in user on the phone (auth.currentUser).
        //  - The app ALWAYS opens on the Welcome page first.
        //  - If Remember Me was NOT ticked, any old session is ended here,
        //    so the user must sign in again.
        //  - isSessionActive() is checked when the user taps "Welcome":
        //      Remember Me ticked AND session active -> Market Dashboard
        //      (this is the sessionactive() arrow in the FSM / DFD)
        //      otherwise -> Sign In page (saved email filled in if remembered)
        // ===================================================================
        val prefs = getSharedPreferences(VaultPulsePrefs.FILE_NAME, Context.MODE_PRIVATE)
        val auth = FirebaseAuth.getInstance()

        if (!prefs.getBoolean(VaultPulsePrefs.KEY_REMEMBER_ME, false)) {
            auth.signOut()                               // no Remember Me: end old session
        }

        val isSessionActive: () -> Boolean = {
            prefs.getBoolean(VaultPulsePrefs.KEY_REMEMBER_ME, false) && auth.currentUser != null
        }
        val startDestination = "get_started"             // always start on Welcome

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val navController = rememberNavController()
                    VaultPulseNavHost(
                        navController = navController,
                        startDestination = startDestination,
                        isSessionActive = isSessionActive
                    )
                }
            }
        }
    }
}

// ===================================================================
// KEY PART 3 - NAVIGATION BETWEEN ALL SCREENS
// Every route (screen) of the app and every arrow in the FSM lives here:
// get_started -> signin -> create_account / forgot_password / dashboard.
// ===================================================================
@Composable
fun VaultPulseNavHost(
    navController: NavHostController,
    startDestination: String = "get_started",
    isSessionActive: () -> Boolean = { false }
) {
    NavHost(navController = navController, startDestination = startDestination) {
        // Welcome page: the Welcome button checks sessionactive() (KEY PART 2)
        //   session active  -> Market Dashboard (Welcome is removed from history)
        //   no session      -> Sign In
        composable("get_started") {
            GetStartedScreen(
                onGetStartedClick = {
                    if (isSessionActive()) {
                        navController.navigate("dashboard") {
                            popUpTo("get_started") { inclusive = true }
                        }
                    } else {
                        navController.navigate("signin")
                    }
                }
            )
        }
        // Sign In page: signIn() == Success -> Market Dashboard (Sign In is removed
        // from the back stack so the phone's Back button can't return to it)
        composable("signin") {
            SignInScreen(
                onSignInSuccess = {
                    navController.navigate("dashboard") {
                        popUpTo("signin") { inclusive = true }
                    }
                },
                onCreateAccountClick = { navController.navigate("create_account") },
                onForgotPasswordClick = { navController.navigate("forgot_password") }
            )
        }
        // Create Account page: createAccount() == Success -> back to Sign In
        composable("create_account") {
            CreateAccountScreen(
                onCreateAccountSuccess = {
                    navController.navigate("signin") {
                        popUpTo("create_account") { inclusive = true }
                    }
                },
                onBackToSignInClick = { navController.popBackStack() }
            )
        }
        // Forgot Password page: reset link sent or "Back to Sign In" -> Sign In
        composable("forgot_password") {
            ForgotPasswordScreen(
                onSendResetLinkClick = { navController.popBackStack() },
                onBackToSignInClick = { navController.popBackStack() }
            )
        }
        // Market Dashboard: logout() ends the Firebase session -> Sign In
        // (KEY PART 16). After logout, sessionactive() is false, so on the next
        // launch the Welcome button goes to Sign In (email still filled in).
        composable("dashboard") {
            MainDashboardScreen(
                onLogout = {
                    FirebaseAuth.getInstance().signOut()
                    navController.navigate("signin") {
                        popUpTo("dashboard") { inclusive = true }
                    }
                }
            )
        }
    }
}

// Shared sizes so the logo and buttons land on the same line on every screen
private val ScreenHorizontalPadding = 24.dp
private val LogoTopSpacing = 24.dp
private val LogoSize = 72.dp
private val ButtonHeight = 52.dp
private val ButtonShape = RoundedCornerShape(14.dp)
private val BottomActionsHeight = 112.dp
private val BottomExtraSpacing = 80.dp
private val GetStartedLogoSize = 200.dp

@Composable
fun VaultPulseHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    logoSize: Dp = LogoSize
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_vaultpulse_logo),
            contentDescription = "VaultPulse Logo",
            modifier = Modifier.size(logoSize)
        )
        Spacer(modifier = Modifier.height(16.dp))
        if (title.isNotBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun VaultPulsePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        shape = ButtonShape,
        modifier = modifier
            .fillMaxWidth()
            .height(ButtonHeight)
    ) {
        Text(text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

// ===================================================================
// KEY PART 4 - SHARED SCREEN LAYOUT
// ===================================================================
/**
 * One layout for every sign-in style screen:
 *  - logo + title pinned at the top (same position on every screen)
 *  - form content in the middle (the whole page scrolls if it doesn't fit)
 *  - main button pinned at the bottom (same position on every screen)
 *  - a fixed-height area under the button for links, so the button never moves
 */
@Composable
fun VaultPulseScreenLayout(
    title: String,
    subtitle: String,
    primaryButtonText: String,
    onPrimaryClick: () -> Unit,
    logoSize: Dp = LogoSize,
    bottomActions: @Composable ColumnScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    // The whole page scrolls as one piece. When everything fits, the flexible
    // spacer pushes the button down to the same line as on the other screens.
    // When the form is too tall (e.g. Create Account with the password checks),
    // the page simply scrolls, so nothing is ever hidden behind the button.
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
    ) {
        val screenHeight = maxHeight
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = screenHeight)
                    .padding(horizontal = ScreenHorizontalPadding),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(LogoTopSpacing))

                VaultPulseHeader(title = title, subtitle = subtitle, logoSize = logoSize)

                Spacer(modifier = Modifier.height(20.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    content = content
                )

                // Flexible gap: fills leftover space so the button lines up across screens
                Spacer(modifier = Modifier.weight(1f))
                Spacer(modifier = Modifier.height(20.dp))

                VaultPulsePrimaryButton(text = primaryButtonText, onClick = onPrimaryClick)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(BottomActionsHeight)
                        .padding(top = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    content = bottomActions
                )

                // Lifts the button and links up from the bottom edge
                Spacer(modifier = Modifier.height(BottomExtraSpacing))
            }
        }
    }
}

// ===================================================================
// KEY PART 5 - WELCOME PAGE (the "Welcome" button goes to Sign In, or straight
// to the Market Dashboard when the session is active - see KEY PART 2 and 3)
// ===================================================================
@Composable
fun GetStartedScreen(onGetStartedClick: () -> Unit) {
    VaultPulseScreenLayout(
        title = "",
        subtitle = "Unified Crypto & Forex Market Tracking. Follow live prices and spot market movements, all in one place.",
        primaryButtonText = "Welcome",
        onPrimaryClick = onGetStartedClick,
        logoSize = GetStartedLogoSize,
        content = {}
    )
}

@Composable
fun SignInScreen(
    onSignInSuccess: () -> Unit,
    onCreateAccountClick: () -> Unit,
    onForgotPasswordClick: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences(VaultPulsePrefs.FILE_NAME, Context.MODE_PRIVATE)
    }

    var email by remember { mutableStateOf(prefs.getString(VaultPulsePrefs.KEY_SAVED_EMAIL, "") ?: "") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var rememberMe by remember { mutableStateOf(prefs.getBoolean(VaultPulsePrefs.KEY_REMEMBER_ME, false)) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var failedAttempts by remember { mutableIntStateOf(0) }
    val maxAttempts = 3

    val auth = remember { FirebaseAuth.getInstance() }

    // ===================================================================
    // KEY PART 6 - ABOUT US POP-UP
    // aboutus(): the "About Us" button sets showAboutDialog = true.
    // close(): the "Close" button (or a tap outside the card) sets it to false.
    // ===================================================================
    if (showAboutDialog) {
        Dialog(
            onDismissRequest = { showAboutDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            // Full-screen box so the card can sit near the top; tapping outside the card closes it
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showAboutDialog = false }
                    .systemBarsPadding()
                    .padding(start = 24.dp, end = 24.dp, top = 96.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_vaultpulse_logo),
                            contentDescription = "VaultPulse Logo",
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "About VaultPulse",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "VaultPulse empowers traders with high-precision, real-time tracking across global cryptocurrency and foreign exchange markets.",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        TextButton(onClick = { showAboutDialog = false }) {
                            Text("Close", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    // ===================================================================
    // KEY PART 7 - SIGN IN WITH FIREBASE (signIn())
    // 1. Block empty fields before contacting Firebase.
    // 2. signInWithEmailAndPassword checks the email and password.
    // ===================================================================
    val onSignInClick: () -> Unit = signIn@{
        if (email.isBlank() || password.isBlank()) {
            Toast.makeText(context, "Please fill in all fields", Toast.LENGTH_SHORT).show()
            return@signIn
        }
        auth.signInWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    // signIn() == Success
                    failedAttempts = 0
                    // ===========================================================
                    // KEY PART 8 - REMEMBER ME: SAVE THE CHOICE
                    // Saved ONLY after a successful sign in, so a wrong email or
                    // password with Remember Me ticked saves nothing and the user
                    // stays on Sign In (the ERROR box in the Remember Me sequence).
                    // If ticked: the flag + email are saved, and Firebase keeps the
                    // session, so next launch Welcome -> straight to the dashboard.
                    // ===========================================================
                    prefs.edit().apply {
                        putBoolean(VaultPulsePrefs.KEY_REMEMBER_ME, rememberMe)
                        if (rememberMe) {
                            putString(VaultPulsePrefs.KEY_SAVED_EMAIL, email.trim())
                        } else {
                            remove(VaultPulsePrefs.KEY_SAVED_EMAIL)
                        }
                        apply()
                    }
                    onSignInSuccess()
                } else {
                    // ===========================================================
                    // KEY PART 9 - signIn() != Success, UP TO 3 ATTEMPTS
                    // Each failure adds 1. On the 3rd failure the user is sent to
                    // Forgot Password; otherwise an error shows attempts left.
                    // ===========================================================
                    failedAttempts++
                    if (failedAttempts >= maxAttempts) {
                        failedAttempts = 0
                        Toast.makeText(
                            context,
                            "Too many failed attempts. Please reset your password.",
                            Toast.LENGTH_LONG
                        ).show()
                        onForgotPasswordClick()
                    } else {
                        val message = task.exception?.localizedMessage ?: ""
                        val userFriendlyMessage = when {
                            message.contains("badly formatted", ignoreCase = true) -> "Please enter a valid email address."
                            message.contains("no user record", ignoreCase = true) -> "No account found with this email."
                            message.contains("password is invalid", ignoreCase = true) -> "Incorrect password. Please try again."
                            else -> "Sign in failed. Please check your email and password."
                        }
                        val remaining = maxAttempts - failedAttempts
                        val attemptsText = if (remaining == 1) "1 attempt left" else "$remaining attempts left"
                        Toast.makeText(context, "$userFriendlyMessage ($attemptsText)", Toast.LENGTH_LONG).show()
                    }
                }
            }
    }

    VaultPulseScreenLayout(
        title = "Sign In",
        subtitle = "Sign in to monitor your Crypto & Forex assets",
        primaryButtonText = "Sign In",
        onPrimaryClick = onSignInClick,
        bottomActions = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Don't have an account?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = onCreateAccountClick) {
                    Text("Create Account", fontWeight = FontWeight.SemiBold)
                }
            }
            OutlinedButton(
                onClick = { showAboutDialog = true },
                shape = ButtonShape
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("About Us")
            }
        }
    ) {
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email Address") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            singleLine = true,
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                val image = if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(imageVector = image, contentDescription = "Toggle password visibility")
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(4.dp))

        // ===================================================================
        // KEY PART 10 - REMEMBER ME CHECKBOX + FORGOT PASSWORD LINK
        // (the Create Account link and About Us button are in bottomActions above)
        // ===================================================================
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.toggleable(
                    value = rememberMe,
                    role = Role.Checkbox,
                    onValueChange = { rememberMe = it }
                )
            ) {
                Checkbox(
                    checked = rememberMe,
                    onCheckedChange = null
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Remember me",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            TextButton(onClick = onForgotPasswordClick) {
                Text(
                    text = "Forgot password",
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun CreateAccountScreen(
    onCreateAccountSuccess: () -> Unit,
    onBackToSignInClick: () -> Unit
) {
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val auth = remember { FirebaseAuth.getInstance() }

    // ===================================================================
    // KEY PART 11 - PASSWORD STRENGTH CHECKS
    // Score = how many rules are met (uppercase, number, special symbol).
    // The account is only created when all 3 are met.
    // ===================================================================
    val hasUppercase = password.any { it.isUpperCase() }
    val hasDigit = password.any { it.isDigit() }
    val hasSpecialChar = password.any { !it.isLetterOrDigit() }
    val strengthScore = listOf(hasUppercase, hasDigit, hasSpecialChar).count { it }

    val onCreateClick: () -> Unit = create@{
        if (strengthScore < 3) {
            Toast.makeText(context, "Please meet all password strength requirements", Toast.LENGTH_SHORT).show()
            return@create
        }
        if (password != confirmPassword) {
            Toast.makeText(context, "Passwords do not match", Toast.LENGTH_SHORT).show()
            return@create
        }
        if (firstName.isBlank() || lastName.isBlank() || email.isBlank()) {
            Toast.makeText(context, "Please fill in all name and email fields", Toast.LENGTH_SHORT).show()
            return@create
        }

        // ===================================================================
        // KEY PART 12 - CREATE ACCOUNT WITH FIREBASE (createAccount())
        // createAccount() == Success: save the full name as the display name,
        // sign out (Firebase signs new users in automatically, but the user
        // should sign in themselves), then go back to Sign In.
        // createAccount() != Success: show the error and stay on this page.
        // ===================================================================
        auth.createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val user = auth.currentUser
                    val profileUpdates = userProfileChangeRequest {
                        displayName = "$firstName $lastName"
                    }
                    // Save the name first, then sign out and return to Sign In
                    val finish = {
                        auth.signOut()
                        Toast.makeText(context, "Account created successfully! Please sign in.", Toast.LENGTH_LONG).show()
                        onCreateAccountSuccess()
                    }
                    if (user != null) {
                        user.updateProfile(profileUpdates).addOnCompleteListener { finish() }
                    } else {
                        finish()
                    }
                } else {
                    val message = task.exception?.localizedMessage ?: ""
                    val userFriendlyMessage = when {
                        message.contains("badly formatted", ignoreCase = true) -> "Please enter a valid email address."
                        message.contains("already in use", ignoreCase = true) -> "An account with this email already exists."
                        message.contains("weak password", ignoreCase = true) -> "Password is too weak. Please add more characters."
                        else -> "Registration failed: $message"
                    }
                    Toast.makeText(context, userFriendlyMessage, Toast.LENGTH_LONG).show()
                }
            }
    }

    VaultPulseScreenLayout(
        title = "Create Account",
        subtitle = "Start tracking your portfolio with VaultPulse",
        primaryButtonText = "Create Account",
        onPrimaryClick = onCreateClick,
        bottomActions = {
            TextButton(onClick = onBackToSignInClick) {
                Text(
                    text = "Already have an account? Sign In",
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = firstName,
                onValueChange = { firstName = it },
                label = { Text("First Name") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = lastName,
                onValueChange = { lastName = it },
                label = { Text("Last Name") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email Address") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            singleLine = true,
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                val image = if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(imageVector = image, contentDescription = "Toggle password visibility")
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        if (password.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = strengthScore / 3f,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = when (strengthScore) {
                    3 -> Color(0xFF22C55E)
                    2 -> Color(0xFFEAB308)
                    else -> Color(0xFFEF4444)
                },
            )
            Spacer(modifier = Modifier.height(4.dp))
            Column(modifier = Modifier.fillMaxWidth()) {
                RequirementRow(text = "At least one uppercase letter", met = hasUppercase)
                RequirementRow(text = "At least one number", met = hasDigit)
                RequirementRow(text = "At least one special symbol", met = hasSpecialChar)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it },
            label = { Text("Confirm Password") },
            singleLine = true,
            visualTransformation = if (confirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                val image = if (confirmPasswordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                    Icon(imageVector = image, contentDescription = "Toggle password visibility")
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun RequirementRow(text: String, met: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(vertical = 1.dp)
    ) {
        Text(
            text = if (met) "✔ " else "❌ ",
            fontSize = 12.sp,
            color = if (met) Color(0xFF22C55E) else Color(0xFFEF4444)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = if (met) Color(0xFF22C55E) else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ForgotPasswordScreen(
    onSendResetLinkClick: (String) -> Unit,
    onBackToSignInClick: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    val context = LocalContext.current
    val auth = remember { FirebaseAuth.getInstance() }

    // ===================================================================
    // KEY PART 13 - FORGOT PASSWORD (forgotPassword())
    // forgotPassword() == Success: Firebase emails a reset link -> back to Sign In.
    // emailNotValid(): empty / badly formatted / unknown email -> stay here.
    // ===================================================================
    val onSendClick: () -> Unit = send@{
        if (email.isBlank()) {
            Toast.makeText(context, "Please enter your email", Toast.LENGTH_SHORT).show()
            return@send
        }
        auth.sendPasswordResetEmail(email)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    Toast.makeText(context, "Reset link sent to your email", Toast.LENGTH_SHORT).show()
                    onSendResetLinkClick(email)
                } else {
                    val message = task.exception?.localizedMessage ?: ""
                    val userFriendlyMessage = when {
                        message.contains("badly formatted", ignoreCase = true) -> "Please enter a valid email address."
                        message.contains("no user record", ignoreCase = true) -> "No account found with this email."
                        else -> "Error sending reset link. Please check your email."
                    }
                    Toast.makeText(context, userFriendlyMessage, Toast.LENGTH_LONG).show()
                }
            }
    }

    VaultPulseScreenLayout(
        title = "Forgot Password",
        subtitle = "Enter your email to receive a password reset link",
        primaryButtonText = "Send Reset Link",
        onPrimaryClick = onSendClick,
        bottomActions = {
            TextButton(onClick = onBackToSignInClick) {
                Text(
                    text = "Back to Sign In",
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    ) {
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email Address") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

data class MarketAsset(
    val name: String,
    val symbol: String,
    val price: String,
    val change: String,
    val isPositive: Boolean,
    val type: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainDashboardScreen(onLogout: () -> Unit) {
    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser
    // ===================================================================
    // KEY PART 14 - DASHBOARD GREETING + AUTO-REFRESH COUNTDOWN
    // The name comes from the display name saved in Create Account.
    // Note: the prices below are sample data; the countdown shows where a
    // live market-data feed would refresh in a future version.
    // ===================================================================
    val displayName = currentUser?.displayName ?: "Trader"

    var isRefreshing by remember { mutableStateOf(false) }
    var countdown by remember { mutableStateOf(15) }
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val tabTitles = listOf("All", "Crypto", "Forex")

    val allAssets = listOf(
        MarketAsset("Bitcoin", "BTC", "$64,250.00", "+3.45%", true, "Crypto"),
        MarketAsset("Ethereum", "ETH", "$3,480.20", "+1.82%", true, "Crypto"),
        MarketAsset("Solana", "SOL", "$142.50", "-0.75%", false, "Crypto"),
        MarketAsset("Euro / US Dollar", "EUR/USD", "$1.0872", "+0.12%", true, "Forex"),
        MarketAsset("British Pound / USD", "GBP/USD", "$1.2745", "-0.18%", false, "Forex"),
        MarketAsset("US Dollar / Yen", "USD/JPY", "¥155.80", "+0.42%", true, "Forex")
    )

    // ===================================================================
    // KEY PART 15 - ALL / CRYPTO / FOREX TAB FILTER
    // ===================================================================
    val filteredAssets = when (selectedTabIndex) {
        1 -> allAssets.filter { it.type == "Crypto" }
        2 -> allAssets.filter { it.type == "Forex" }
        else -> allAssets
    }

    LaunchedEffect(key1 = true) {
        while (true) {
            delay(1000L)
            if (countdown > 0) {
                countdown--
            } else {
                countdown = 15
                isRefreshing = true
                delay(1000L)
                isRefreshing = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_vaultpulse_logo),
                            contentDescription = "VaultPulse Logo",
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Market Dashboard",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    // KEY PART 16 - LOGOUT button (logic is in the NavHost, KEY PART 3)
                    IconButton(onClick = onLogout) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Logout")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Welcome back, $displayName!",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isRefreshing) "Updating live data feeds..." else "Auto-refreshing in ${countdown}s",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            item {
                TabRow(selectedTabIndex = selectedTabIndex) {
                    tabTitles.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTabIndex == index,
                            onClick = { selectedTabIndex = index },
                            text = { Text(title, fontWeight = FontWeight.Bold) }
                        )
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Portfolio Trend",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "+4.85% (24h)",
                                color = Color(0xFF22C55E),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                            Color.Transparent
                                        )
                                    ),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .padding(8.dp)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val width = size.width
                                val height = size.height

                                val gridLines = 4
                                for (i in 0..gridLines) {
                                    val y = (height / gridLines) * i
                                    drawLine(
                                        color = Color.Gray.copy(alpha = 0.15f),
                                        start = Offset(0f, y),
                                        end = Offset(width, y),
                                        strokeWidth = 1.dp.toPx()
                                    )
                                }

                                val path = Path().apply {
                                    moveTo(0f, height * 0.75f)
                                    cubicTo(
                                        width * 0.25f, height * 0.3f,
                                        width * 0.5f, height * 0.85f,
                                        width, height * 0.25f
                                    )
                                    lineTo(width, height)
                                    lineTo(0f, height)
                                    close()
                                }

                                drawPath(
                                    path = path,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0xFF22C55E).copy(alpha = 0.35f),
                                            Color(0xFF22C55E).copy(alpha = 0.0f)
                                        )
                                    )
                                )

                                val strokePath = Path().apply {
                                    moveTo(0f, height * 0.75f)
                                    cubicTo(
                                        width * 0.25f, height * 0.3f,
                                        width * 0.5f, height * 0.85f,
                                        width, height * 0.25f
                                    )
                                }
                                drawPath(
                                    path = strokePath,
                                    color = Color(0xFF22C55E),
                                    style = Stroke(width = 3.dp.toPx())
                                )

                                val points = listOf(
                                    Offset(0f, height * 0.75f),
                                    Offset(width * 0.33f, height * 0.45f),
                                    Offset(width * 0.66f, height * 0.6f),
                                    Offset(width, height * 0.25f)
                                )
                                points.forEach { pt ->
                                    drawCircle(
                                        color = Color.White,
                                        radius = 4.dp.toPx(),
                                        center = pt
                                    )
                                    drawCircle(
                                        color = Color(0xFF22C55E),
                                        radius = 2.5.dp.toPx(),
                                        center = pt
                                    )
                                }
                            }
                        }
                    }
                }
            }

            items(filteredAssets) { asset ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = asset.symbol.take(2),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(text = asset.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text(text = asset.type, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(text = asset.price, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(
                                text = asset.change,
                                color = if (asset.isPositive) Color(0xFF22C55E) else Color(0xFFEF4444),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }
    }
}