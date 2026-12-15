package kz.alfasoft.mycompany.ui.leave

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kz.alfasoft.mycompany.domain.LeaveField
import kz.alfasoft.mycompany.domain.model.LeaveType
import kz.alfasoft.mycompany.ui.AppViewModelProvider
import kz.alfasoft.mycompany.ui.auth.FormError
import kz.alfasoft.mycompany.ui.auth.SubmitButton
import kz.alfasoft.mycompany.ui.components.AppScaffold
import kz.alfasoft.mycompany.ui.components.DateField
import kz.alfasoft.mycompany.ui.components.DatePickerModal
import kz.alfasoft.mycompany.ui.components.SectionCard
import kz.alfasoft.mycompany.ui.components.daysLabel

private enum class PickerTarget { START, END }

@Composable
fun LeaveFormScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    vm: LeaveFormViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.done) { if (state.done) onSaved() }
    var picker by rememberSaveable { mutableStateOf<PickerTarget?>(null) }
    val draft = state.draft

    AppScaffold(title = if (state.isEdit) "Изменить заявку" else "Новая заявка", onBack = onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AnimatedVisibility(!state.online) {
                SectionCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.CloudOff, null)
                        Text(
                            "Нет сети. Заявка сохранится на устройстве и уйдёт руководителю, как только появится интернет",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            Text("Тип", style = MaterialTheme.typography.titleSmall)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                LeaveType.entries.forEachIndexed { i, type ->
                    SegmentedButton(
                        selected = draft.type == type,
                        onClick = { vm.onType(type) },
                        shape = SegmentedButtonDefaults.itemShape(i, LeaveType.entries.size),
                    ) {
                        Text(
                            when (type) {
                                LeaveType.VACATION -> "Отпуск"
                                LeaveType.SICK -> "Больничный"
                                LeaveType.UNPAID -> "За свой счёт"
                            },
                            maxLines = 1,
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DateField("Начало", draft.startDate, { picker = PickerTarget.START }, Modifier.weight(1f), state.errors[LeaveField.START])
                DateField("Окончание", draft.endDate, { picker = PickerTarget.END }, Modifier.weight(1f), state.errors[LeaveField.END])
            }

            // Итог считается сразу: сколько дней и сколько останется.
            draft.days?.let { days ->
                SectionCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                    Text(daysLabel(days), style = MaterialTheme.typography.headlineSmall)
                    state.remainingAfter?.let { left ->
                        Text(
                            if (left >= 0) "После согласования останется ${daysLabel(left)}" else "Не хватает ${daysLabel(-left)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (left >= 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.error,
                        )
                    }
                    if (draft.type != LeaveType.VACATION) {
                        Text(
                            if (draft.type == LeaveType.SICK) "Больничный не расходует дни отпуска" else "Отпуск за свой счёт не расходует дни отпуска",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = draft.reason,
                onValueChange = vm::onReason,
                label = { Text(if (draft.type == LeaveType.UNPAID) "Причина (обязательно)" else "Комментарий") },
                isError = state.errors[LeaveField.REASON] != null,
                supportingText = { Text(state.errors[LeaveField.REASON] ?: "${draft.reason.length}/500") },
                minLines = 3,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            )

            if (draft.type == LeaveType.VACATION && state.available != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Info, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "Доступно ${daysLabel(state.available ?: 0)}. Отпуск нельзя оформить задним числом",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            FormError(state.formError)
            SubmitButton(
                label = when {
                    !state.online -> "Сохранить и отправить позже"
                    state.isEdit -> "Сохранить изменения"
                    else -> "Отправить на согласование"
                },
                submitting = state.submitting,
                onClick = vm::submit,
            )
        }
    }

    picker?.let { target ->
        // Больничный можно оформить задним числом, отпуск — только с сегодняшнего дня.
        val min = if (draft.type == LeaveType.SICK) null else state.today
        DatePickerModal(
            initial = if (target == PickerTarget.START) draft.startDate else draft.endDate ?: draft.startDate,
            minDate = if (target == PickerTarget.END) draft.startDate ?: min else min,
            onPick = { if (target == PickerTarget.START) vm.onStart(it) else vm.onEnd(it) },
            onDismiss = { picker = null },
        )
    }
}
