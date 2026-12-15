package kz.alfasoft.mycompany.ui

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kz.alfasoft.mycompany.AppContainer
import kz.alfasoft.mycompany.MyCompanyApp
import kz.alfasoft.mycompany.ui.approvals.ApprovalsViewModel
import kz.alfasoft.mycompany.ui.auth.LoginViewModel
import kz.alfasoft.mycompany.ui.auth.SignUpViewModel
import kz.alfasoft.mycompany.ui.courses.CourseDetailViewModel
import kz.alfasoft.mycompany.ui.courses.CoursesViewModel
import kz.alfasoft.mycompany.ui.courses.MyLearningViewModel
import kz.alfasoft.mycompany.ui.home.HomeViewModel
import kz.alfasoft.mycompany.ui.leave.LeaveDetailViewModel
import kz.alfasoft.mycompany.ui.leave.LeaveFormViewModel
import kz.alfasoft.mycompany.ui.leave.LeaveViewModel
import kz.alfasoft.mycompany.ui.navigation.AppViewModel
import kz.alfasoft.mycompany.ui.notifications.NotificationsViewModel
import kz.alfasoft.mycompany.ui.org.EmployeeDetailViewModel
import kz.alfasoft.mycompany.ui.org.OrgViewModel
import kz.alfasoft.mycompany.ui.profile.ChangePasswordViewModel
import kz.alfasoft.mycompany.ui.profile.EditAccountViewModel
import kz.alfasoft.mycompany.ui.profile.ProfileViewModel

private fun CreationExtras.container(): AppContainer = (this[APPLICATION_KEY] as MyCompanyApp).container

/** Фабрика ViewModel: зависимости берутся из AppContainer, аргументы маршрута — из SavedStateHandle. */
object AppViewModelProvider {
    val Factory = viewModelFactory {
        initializer { AppViewModel(container()) }
        initializer { LoginViewModel(container().authRepository) }
        initializer { SignUpViewModel(container().authRepository) }
        initializer { HomeViewModel(container()) }
        initializer { OrgViewModel(container(), createSavedStateHandle()) }
        initializer { EmployeeDetailViewModel(container(), createSavedStateHandle()) }
        initializer { CoursesViewModel(container(), createSavedStateHandle()) }
        initializer { CourseDetailViewModel(container(), createSavedStateHandle()) }
        initializer { MyLearningViewModel(container()) }
        initializer { LeaveViewModel(container()) }
        initializer { LeaveFormViewModel(container(), createSavedStateHandle()) }
        initializer { LeaveDetailViewModel(container(), createSavedStateHandle()) }
        initializer { ApprovalsViewModel(container()) }
        initializer { NotificationsViewModel(container()) }
        initializer { ProfileViewModel(container()) }
        initializer { EditAccountViewModel(container(), createSavedStateHandle()) }
        initializer { ChangePasswordViewModel(container()) }
    }
}
