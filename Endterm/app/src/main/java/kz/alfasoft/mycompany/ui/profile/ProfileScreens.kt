package kz.alfasoft.mycompany.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Badge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kz.alfasoft.mycompany.domain.model.AuthState
import kz.alfasoft.mycompany.domain.model.Role
import kz.alfasoft.mycompany.domain.model.User
import kz.alfasoft.mycompany.ui.AppViewModelProvider
import kz.alfasoft.mycompany.ui.auth.AuthField
import kz.alfasoft.mycompany.ui.auth.FormError
import kz.alfasoft.mycompany.ui.auth.PasswordField
import kz.alfasoft.mycompany.ui.auth.SubmitButton
import kz.alfasoft.mycompany.ui.components.AppScaffold
import kz.alfasoft.mycompany.ui.components.ConfirmDialog
import kz.alfasoft.mycompany.ui.components.GuestGate
import kz.alfasoft.mycompany.ui.components.InitialsAvatar
import kz.alfasoft.mycompany.ui.components.NavRow
import kz.alfasoft.mycompany.ui.components.Pill
import kz.alfasoft.mycompany.ui.components.SectionCard
import kz.alfasoft.mycompany.ui.components.requestsLabel

@Composable
fun ProfileScreen(
    onLogin: () -> Unit,
    onSignUp: () -> Unit,
    onEditAccount: () -> Unit,
    onChangePassword: () -> Unit,
    onOpenEmployee: (Int) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenMyLearning: () -> Unit,
    vm: ProfileViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    var confirmLogout by rememberSaveable { mutableStateOf(false) }
    val user = (state.auth as? AuthState.Authenticated)?.user

    AppScaffold(
        title = "Профиль",
        refreshing = state.refresh.refreshing,
        onRefresh = if (user != null) ({ vm.refresh() }) else null,
    ) { padding ->
        if (user == null) {
            GuestGate(
                icon = Icons.Outlined.Person,
                title = "Вы не вошли",
                message = "Войдите или создайте аккаунт. Если ваш email есть в справочнике, аккаунт сразу привяжется к карточке сотрудника",
                features = listOf(
                    "Профиль и карточка сотрудника",
                    "Заявки на отпуск и согласования",
                    "Запись на курсы",
                    "Уведомления о решениях",
                ),
                onLogin = onLogin,
                onSignUp = onSignUp,
                contentPadding = padding,
            )
            return@AppScaffold
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ProfileHeader(user)
            state.refresh.error?.let {
                Text(
                    "Показаны сохранённые данные: ${it.message}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SectionCard(title = "Аккаунт") {
                NavRow(Icons.Outlined.AlternateEmail, user.email, subtitle = "Логин: ${user.username}")
                NavRow(Icons.Outlined.ManageAccounts, "Изменить логин и email", onClick = onEditAccount)
                NavRow(Icons.Outlined.Password, "Сменить пароль", onClick = onChangePassword)
            }
            SectionCard(title = "Работа") {
                val employee = user.employee
                if (employee != null) {
                    NavRow(Icons.Outlined.Badge, "Моя карточка сотрудника", subtitle = employee.position, onClick = { onOpenEmployee(employee.id) })
                    NavRow(Icons.Outlined.School, "Моё обучение", onClick = onOpenMyLearning)
                } else {
                    NavRow(Icons.Outlined.Badge, "Карточка не привязана", subtitle = "Обратитесь к администратору")
                }
                NavRow(
                    Icons.Outlined.Notifications, "Уведомления",
                    onClick = onOpenNotifications,
                    trailing = if (state.unread > 0) ({ Badge { Text("${state.unread}") } }) else null,
                )
            }
            SectionCard(onClick = { confirmLogout = true }) {
                NavRow(Icons.AutoMirrored.Outlined.Logout, if (state.loggingOut) "Выходим…" else "Выйти", tint = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (confirmLogout) {
        ConfirmDialog(
            title = "Выйти из аккаунта?",
            text = if (state.pendingSync > 0) {
                "Не отправлены ${requestsLabel(state.pendingSync)}. После выхода они будут удалены с устройства."
            } else {
                "Личные данные будут удалены с устройства. Справочник и каталог курсов останутся доступны."
            },
            confirmLabel = "Выйти",
            destructive = true,
            onConfirm = { confirmLogout = false; vm.logout() },
            onDismiss = { confirmLogout = false },
        )
    }
}

@Composable
private fun ProfileHeader(user: User) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        InitialsAvatar(user.initials, user.employeeId ?: user.id, size = 96.dp, highlighted = true)
        Text(
            user.employee?.let { "${it.lastName} ${it.firstName}" } ?: user.username,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp),
        )
        user.employee?.let {
            Text("${it.position} · ${it.departmentName}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        val role = when {
            user.role == Role.ADMIN -> "Администратор"
            user.isManager -> "Руководитель"
            else -> "Сотрудник"
        }
        Pill(role, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, Modifier.padding(top = 8.dp))
    }
}

@Composable
fun EditAccountScreen(onBack: () -> Unit, vm: EditAccountViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.done) { if (state.done) onBack() }
    AppScaffold(title = "Аккаунт", onBack = onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AuthField(state.username, vm::onUsername, "Логин", Icons.Outlined.Person, state.errors["username"])
            AuthField(state.email, vm::onEmail, "Email", Icons.Outlined.AlternateEmail, state.errors["email"], KeyboardType.Email, ImeAction.Done)
            FormError(state.formError)
            SubmitButton("Сохранить", state.submitting, vm::submit)
        }
    }
}

@Composable
fun ChangePasswordScreen(onBack: () -> Unit, vm: ChangePasswordViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.done) { if (state.done) onBack() }
    AppScaffold(title = "Смена пароля", onBack = onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PasswordField(state.current, vm::onCurrent, "Текущий пароль", state.errors["currentPassword"])
            PasswordField(state.new, vm::onNew, "Новый пароль", state.errors["newPassword"], supporting = "8–72 символа, буквы и цифры")
            PasswordField(state.confirm, vm::onConfirm, "Повторите пароль", state.errors["confirm"], imeAction = ImeAction.Done, onDone = vm::submit)
            Text(
                "После смены пароля другие устройства выйдут из аккаунта",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FormError(state.formError)
            SubmitButton("Сменить пароль", state.submitting, vm::submit)
        }
    }
}
