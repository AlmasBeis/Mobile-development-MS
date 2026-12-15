package kz.alfasoft.mycompany.ui.courses

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kz.alfasoft.mycompany.domain.model.Course
import kz.alfasoft.mycompany.domain.model.Enrollment
import kz.alfasoft.mycompany.domain.model.EnrollmentStatus
import kz.alfasoft.mycompany.ui.AppViewModelProvider
import kz.alfasoft.mycompany.ui.LoadableContent
import kz.alfasoft.mycompany.ui.components.AppScaffold
import kz.alfasoft.mycompany.ui.components.ConfirmDialog
import kz.alfasoft.mycompany.ui.components.EmptyState
import kz.alfasoft.mycompany.ui.components.EnrollmentChip
import kz.alfasoft.mycompany.ui.components.Pill
import kz.alfasoft.mycompany.ui.components.SectionCard
import kz.alfasoft.mycompany.ui.components.SkeletonCards
import kz.alfasoft.mycompany.ui.components.StatTile
import kz.alfasoft.mycompany.ui.components.formatRelative
import kz.alfasoft.mycompany.ui.components.hoursLabel

@Composable
fun CoursesScreen(
    onOpenCourse: (Int) -> Unit,
    onOpenMyLearning: () -> Unit,
    onLogin: () -> Unit,
    vm: CoursesViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    AppScaffold(
        title = "Обучение",
        refreshing = state.courses.refreshing,
        onRefresh = { vm.refresh() },
        actions = {
            TextButton(onClick = if (state.user != null) onOpenMyLearning else onLogin) {
                Icon(if (state.user != null) Icons.Outlined.TaskAlt else Icons.Outlined.Lock, null, Modifier.size(18.dp))
                Text("Моё обучение", Modifier.padding(start = 6.dp))
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize()) {
            OutlinedTextField(
                value = state.query,
                onValueChange = vm::onQuery,
                placeholder = { Text("Поиск курса") },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                trailingIcon = { if (state.query.isNotEmpty()) IconButton(onClick = { vm.onQuery("") }) { Icon(Icons.Outlined.Clear, "Очистить") } },
                singleLine = true,
                shape = MaterialTheme.shapes.extraLarge,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedIndicatorColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { FilterChip(selected = state.category == null, onClick = { vm.onCategory(null) }, label = { Text("Все") }) }
                items(state.categories) { c ->
                    FilterChip(selected = state.category == c, onClick = { vm.onCategory(c) }, label = { Text(c) })
                }
            }
            LoadableContent(
                state = state.courses,
                onRetry = { vm.refresh() },
                isEmpty = { it.isEmpty() },
                skeleton = { SkeletonCards(4) },
                empty = {
                    if (state.query.isNotBlank() || state.category != null) {
                        EmptyState(Icons.Outlined.SearchOff, "Ничего не нашли", "Измените запрос или категорию")
                    } else {
                        EmptyState(Icons.Outlined.School, "Каталог пуст", "Курсы появятся, когда администратор их опубликует")
                    }
                },
            ) { courses ->
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = padding.calculateBottomPadding()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(courses, key = { it.id }) { course ->
                        CourseCard(course, onClick = { onOpenCourse(course.id) }, modifier = Modifier.animateItem())
                    }
                }
            }
        }
    }
}

@Composable
private fun CourseCard(course: Course, onClick: () -> Unit, modifier: Modifier = Modifier) {
    SectionCard(onClick = onClick, modifier = modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primaryContainer) {
                Icon(
                    Icons.AutoMirrored.Outlined.MenuBook, null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(12.dp).size(24.dp),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(course.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    course.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Pill(course.category, MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant)
            Pill(hoursLabel(course.hours), MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant, icon = Icons.Outlined.Schedule)
            course.myEnrollment?.let { EnrollmentChip(it.status) }
        }
    }
}

@Composable
fun CourseDetailScreen(
    onBack: () -> Unit,
    onLogin: () -> Unit,
    vm: CourseDetailViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    var confirmDrop by remember { mutableStateOf(false) }

    AppScaffold(title = "Курс", onBack = onBack, refreshing = state.course.refreshing, onRefresh = { vm.refresh() }) { padding ->
        LoadableContent(
            state = state.course,
            onRetry = { vm.refresh() },
            skeleton = { SkeletonCards(3) },
            empty = { EmptyState(Icons.Outlined.School, "Курс не найден", "Возможно, его сняли с публикации") },
        ) { course ->
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = padding.calculateBottomPadding()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill(course.category, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(course.title, style = MaterialTheme.typography.headlineMedium)
                        Text(course.description, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        StatTile(hoursLabel(course.hours), "длительность", Icons.Outlined.Schedule)
                        StatTile(course.enrolledCount.toString(), "учатся сейчас", Icons.Outlined.Groups, tint = MaterialTheme.colorScheme.secondary)
                        StatTile(
                            course.avgScore?.let { "%.0f".format(it) } ?: "—", "средний балл", Icons.Outlined.EmojiEvents,
                            tint = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
                item {
                    val my = course.myEnrollment
                    SectionCard {
                        when {
                            state.user == null -> {
                                Text("Войдите, чтобы записаться на курс", style = MaterialTheme.typography.bodyLarge)
                                Button(onClick = onLogin, modifier = Modifier.fillMaxWidth()) { Text("Войти") }
                            }
                            state.user?.hasEmployeeCard != true -> Text(
                                "Запись доступна сотрудникам: к аккаунту не привязана карточка",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            my != null && my.status == EnrollmentStatus.ENROLLED -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Вы проходите этот курс", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    EnrollmentChip(my.status)
                                }
                                OutlinedButton(onClick = { confirmDrop = true }, enabled = !state.busy && state.online, modifier = Modifier.fillMaxWidth()) {
                                    Text("Отказаться от курса")
                                }
                            }
                            my != null && my.status == EnrollmentStatus.COMPLETED -> {
                                Text("Курс пройден" + (my.score?.let { " · оценка $it" } ?: ""), style = MaterialTheme.typography.titleMedium)
                            }
                            else -> {
                                Text(
                                    if (my?.status == EnrollmentStatus.DROPPED) "Вы отказывались от курса. Можно записаться снова" else "Запись открыта",
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                Button(onClick = vm::enroll, enabled = !state.busy && state.online, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                                    if (state.busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                    else Text("Записаться")
                                }
                            }
                        }
                        if (!state.online && state.user != null) {
                            Text(
                                "Нет сети: запись и отказ станут доступны при подключении",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (confirmDrop) {
                ConfirmDialog(
                    title = "Отказаться от курса?",
                    text = "Прогресс сохранится, записаться снова можно в любой момент.",
                    confirmLabel = "Отказаться",
                    destructive = true,
                    onConfirm = { confirmDrop = false; course.myEnrollment?.let { vm.drop(it.id) } },
                    onDismiss = { confirmDrop = false },
                )
            }
        }
    }
}

@Composable
fun MyLearningScreen(
    onBack: () -> Unit,
    onOpenCourse: (Int) -> Unit,
    onOpenCatalog: () -> Unit,
    vm: MyLearningViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    var dropping by remember { mutableStateOf<Enrollment?>(null) }

    AppScaffold(title = "Моё обучение", onBack = onBack, refreshing = state.items.refreshing, onRefresh = { vm.refresh() }) { padding ->
        Column(Modifier.fillMaxSize()) {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(LearningFilter.entries) { f ->
                    FilterChip(
                        selected = state.filter == f,
                        onClick = { vm.onFilter(f) },
                        label = { Text("${f.label} · ${state.counts[f] ?: 0}") },
                    )
                }
            }
            LoadableContent(
                state = state.items,
                onRetry = { vm.refresh() },
                isEmpty = { it.isEmpty() },
                skeleton = { SkeletonCards(3) },
                empty = {
                    EmptyState(
                        Icons.Outlined.School,
                        if (state.filter == LearningFilter.ACTIVE) "Нет курсов в процессе" else "Здесь пока пусто",
                        "Выберите курс в каталоге и запишитесь",
                        actionLabel = "Открыть каталог",
                        onAction = onOpenCatalog,
                    )
                },
            ) { items ->
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = padding.calculateBottomPadding()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(items, key = { it.id }) { item ->
                        SectionCard(onClick = { onOpenCourse(item.courseId) }, modifier = Modifier.animateItem()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(item.courseTitle, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                EnrollmentChip(item.status)
                            }
                            Text(
                                "${item.courseCategory} · ${hoursLabel(item.courseHours)} · обновлено ${formatRelative(item.updatedAt)}" +
                                    (item.score?.let { " · оценка $it" } ?: ""),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (item.status == EnrollmentStatus.ENROLLED) {
                                TextButton(onClick = { dropping = item }, enabled = state.busyId == null) {
                                    Text(if (state.busyId == item.id) "Отменяем…" else "Отказаться", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    dropping?.let { item ->
        ConfirmDialog(
            title = "Отказаться от курса?",
            text = "«${item.courseTitle}» пропадёт из курсов в процессе. Записаться снова можно в каталоге.",
            confirmLabel = "Отказаться",
            destructive = true,
            onConfirm = { dropping = null; vm.drop(item) },
            onDismiss = { dropping = null },
        )
    }
}
