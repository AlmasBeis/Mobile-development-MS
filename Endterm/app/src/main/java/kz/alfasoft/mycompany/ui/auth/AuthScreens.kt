package kz.alfasoft.mycompany.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kz.alfasoft.mycompany.ui.AppViewModelProvider
import kz.alfasoft.mycompany.ui.components.AppScaffold
import kz.alfasoft.mycompany.ui.components.SectionCard

@Composable
fun WelcomeScreen(onLogin: () -> Unit, onSignUp: () -> Unit, onGuest: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(scheme.primaryContainer, scheme.surface, scheme.surface))),
    ) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(Modifier.height(24.dp))
            Surface(shape = RoundedCornerShape(28.dp), color = scheme.primary, modifier = Modifier.size(72.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Business, null, tint = scheme.onPrimary, modifier = Modifier.size(38.dp))
                }
            }
            Text("MyCompany", style = MaterialTheme.typography.displaySmall)
            Text(
                "HR-портал компании: коллеги, обучение и отпуска в одном приложении",
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Feature(Icons.Outlined.Groups, "Оргструктура", "Отделы, руководители и контакты коллег")
            Feature(Icons.Outlined.School, "Обучение", "Каталог курсов и запись в один тап")
            Feature(Icons.Outlined.BeachAccess, "Отпуска", "Баланс дней, заявки и согласование — даже без сети")
            Spacer(Modifier.weight(1f))
            Button(onClick = onLogin, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Войти") }
            OutlinedButton(onClick = onSignUp, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Создать аккаунт") }
            TextButton(onClick = onGuest, modifier = Modifier.fillMaxWidth()) { Text("Продолжить как гость") }
        }
    }
}

@Composable
private fun Feature(icon: ImageVector, title: String, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(12.dp).size(24.dp))
        }
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun LoginScreen(
    onBack: () -> Unit,
    onSuccess: () -> Unit,
    onSignUp: () -> Unit,
    vm: LoginViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current
    LaunchedEffect(state.done) { if (state.done) onSuccess() }

    AppScaffold(title = "Вход", onBack = onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("С возвращением!", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Войдите рабочим username или email",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            AuthField(
                value = state.login, onValueChange = vm::onLogin, label = "Username или email",
                icon = Icons.Outlined.Person, error = state.loginError, keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
            )
            PasswordField(
                value = state.password, onValueChange = vm::onPassword, label = "Пароль", error = state.passwordError,
                imeAction = ImeAction.Done, onDone = { focus.clearFocus(); vm.submit() },
            )
            FormError(state.formError)
            SubmitButton("Войти", state.submitting) { focus.clearFocus(); vm.submit() }
            TextButton(onClick = onSignUp, modifier = Modifier.fillMaxWidth()) { Text("Нет аккаунта? Зарегистрироваться") }
        }
    }
}

@Composable
fun SignUpScreen(
    onBack: () -> Unit,
    onSuccess: () -> Unit,
    onLogin: () -> Unit,
    vm: SignUpViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current
    LaunchedEffect(state.done) { if (state.done) onSuccess() }

    AppScaffold(title = "Регистрация", onBack = onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Новый аккаунт", style = MaterialTheme.typography.headlineMedium)
            SectionCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                Text(
                    "Укажите рабочий email — аккаунт сам привяжется к вашей карточке сотрудника, " +
                        "и станут доступны отпуска и запись на курсы.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            AuthField(state.username, vm::onUsername, "Username", Icons.Outlined.Person, state.errors["username"], imeAction = ImeAction.Next)
            AuthField(
                state.email, vm::onEmail, "Рабочий email", Icons.Outlined.AlternateEmail, state.errors["email"],
                keyboardType = KeyboardType.Email, imeAction = ImeAction.Next,
            )
            PasswordField(
                state.password, vm::onPassword, "Пароль", state.errors["password"],
                supporting = "Не короче 8 символов, буквы и цифры", imeAction = ImeAction.Next,
            )
            PasswordField(
                state.confirm, vm::onConfirm, "Повторите пароль", state.errors["confirm"],
                imeAction = ImeAction.Done, onDone = { focus.clearFocus(); vm.submit() },
            )
            FormError(state.formError)
            SubmitButton("Создать аккаунт", state.submitting) { focus.clearFocus(); vm.submit() }
            TextButton(onClick = onLogin, modifier = Modifier.fillMaxWidth()) { Text("Уже есть аккаунт? Войти") }
        }
    }
}

@Composable
fun AuthField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: ImageVector,
    error: String?,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = { Icon(icon, null) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    error: String?,
    supporting: String? = null,
    imeAction: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {},
) {
    var visible by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = { Icon(Icons.Outlined.Lock, null) },
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = if (visible) "Скрыть пароль" else "Показать пароль",
                )
            }
        },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        isError = error != null,
        supportingText = (error ?: supporting)?.let { { Text(it) } },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun FormError(message: String?) {
    if (message == null) return
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
        Text(
            message,
            color = MaterialTheme.colorScheme.onErrorContainer,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(14.dp),
        )
    }
}

@Composable
fun SubmitButton(label: String, submitting: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = !submitting,
        modifier = Modifier.fillMaxWidth().height(52.dp).padding(top = 4.dp),
    ) {
        if (submitting) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
        } else {
            Text(label, textAlign = TextAlign.Center)
        }
    }
}
