package kz.alfasoft.mycompany.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Текущая дата и время. Вынесено, чтобы логику можно было тестировать с фиксированной датой. */
interface AppClock {
    fun today(): LocalDate
    fun now(): Instant

    object System : AppClock {
        override fun today(): LocalDate = LocalDate.now(ZoneId.systemDefault())
        override fun now(): Instant = Instant.now()
    }
}
