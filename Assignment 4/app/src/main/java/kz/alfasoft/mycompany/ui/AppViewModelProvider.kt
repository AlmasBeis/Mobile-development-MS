package kz.alfasoft.mycompany.ui

import androidx.lifecycle.createSavedStateHandle
import kotlinx.coroutines.flow.combine
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import kz.alfasoft.mycompany.AppContainer
import kz.alfasoft.mycompany.MyCompanyApp
import kz.alfasoft.mycompany.ui.approvals.ApprovalsViewModel
import kz.alfasoft.mycompany.ui.employee.EmployeeDetailViewModel
import kz.alfasoft.mycompany.ui.home.HomeViewModel
import kz.alfasoft.mycompany.ui.leave.LeaveViewModel
import kz.alfasoft.mycompany.ui.leavedetail.LeaveDetailViewModel
import kz.alfasoft.mycompany.ui.leaveform.LeaveFormViewModel
import kz.alfasoft.mycompany.ui.login.LoginViewModel
import kz.alfasoft.mycompany.ui.org.OrgViewModel
import kz.alfasoft.mycompany.ui.navigation.AppViewModel
import kz.alfasoft.mycompany.ui.profile.ProfileViewModel
import kz.alfasoft.mycompany.ui.staff.StaffDetailViewModel

private fun CreationExtras.container(): AppContainer =
    (this[APPLICATION_KEY] as MyCompanyApp).container

object AppViewModelProvider {
    val Factory = viewModelFactory {
        initializer {
            val c = container()
            AppViewModel(c.employeeRepository, c.sessionRepository)
        }
        initializer {
            val c = container()
            LoginViewModel(c.employeeRepository, c.sessionRepository)
        }
        initializer {
            val c = container()
            HomeViewModel(c.employeeRepository, c.leaveRepository, c.sessionRepository, c.clock)
        }
        initializer {
            val c = container()
            ProfileViewModel(c.employeeRepository, c.leaveRepository, c.sessionRepository, c.clock)
        }
        initializer {
            val c = container()
            EmployeeDetailViewModel(createSavedStateHandle(), c.employeeRepository, c.leaveRepository, c.clock)
        }
        initializer {
            val c = container()
            LeaveViewModel(c.employeeRepository, c.leaveRepository, c.sessionRepository, c.clock)
        }
        initializer {
            val c = container()
            // Сессия — из демо-данных, справочник — из API: связываем по email.
            val currentUserEmail = combine(c.sessionRepository.currentUserId, c.employeeRepository.employees) { id, all ->
                all.firstOrNull { it.id == id }?.email
            }
            OrgViewModel(createSavedStateHandle(), c.orgRepository, currentUserEmail)
        }
        initializer {
            val c = container()
            LeaveFormViewModel(createSavedStateHandle(), c.employeeRepository, c.leaveRepository, c.sessionRepository, c.clock)
        }
        initializer {
            val c = container()
            LeaveDetailViewModel(createSavedStateHandle(), c.employeeRepository, c.leaveRepository, c.sessionRepository, c.clock)
        }
        initializer {
            val c = container()
            ApprovalsViewModel(c.employeeRepository, c.leaveRepository, c.sessionRepository, c.clock)
        }
        initializer {
            val c = container()
            StaffDetailViewModel(createSavedStateHandle(), c.orgRepository, c.clock)
        }
    }
}
