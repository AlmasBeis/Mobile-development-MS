package kz.alfasoft.mycompany.domain.model

/** Кто сейчас пользуется приложением. */
sealed interface AuthState {
    /** Сессия ещё читается из DataStore. */
    data object Loading : AuthState

    /** Гость: каталог и оргструктура без контактов, остальное — после входа. */
    data class Guest(val onboarded: Boolean) : AuthState

    data class Authenticated(val user: User) : AuthState
}

/** Почему сессия закончилась без участия пользователя. */
enum class SessionEndReason(val message: String) {
    EXPIRED("Сессия истекла. Войдите снова"),
    REVOKED("Сессия завершена на другом устройстве или сменён пароль. Войдите снова"),
    BLOCKED("Аккаунт заблокирован. Обратитесь к администратору"),
}
