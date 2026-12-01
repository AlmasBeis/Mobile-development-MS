# MyCompany API

Assignment 4 is the MyCompany HR portal, now connected to a REST API. The **Org chart** tab and the employee card load their data with Retrofit from the API (`Web Dev/hw3`): departments, employees, managers and subordinates. Leave requests, approvals and the vacation ledger still work offline in Room

### Screenshots

Loading, then employees grouped by department. Search (`?q=`) and department chips (`?departmentId=`) are sent to the API.

![org-loading.png](docs/screenshots/org-loading.png)
![org-list.png](docs/screenshots/org-list.png)

The **Иерархия** tab builds the reporting tree from `managerId`. It opens on the path to the signed-in user, who is highlighted.

![org-hierarchy.png](docs/screenshots/org-hierarchy.png)

The employee card shows the department, contacts, manager, direct reports (`?managerId=`) and colleagues.

![staff-detail.png](docs/screenshots/staff-detail.png)

The API is stopped: the error state appears with a retry button.

![org-error.png](docs/screenshots/org-error.png)

On Android 17 the app asks for local network access on first launch (see below).

![permission.png](docs/screenshots/permission.png)

## Architecture

```
ui/              Compose screens, one ViewModel per screen, reusable components, navigation
  org/           OrgScreen (tabs: all employees / hierarchy), OrgViewModel, HierarchyTree
  staff/         StaffDetailScreen + StaffDetailViewModel: employee card from the API
  UiState.kt     Loading / Success / Error
domain/          Pure Kotlin: LeaveWorkflow, LeaveRequestValidator, LeaveLedger,
                 StaffDirectory (grouping by department, reporting tree)
data/remote/     Retrofit: OrgApi, NetworkModule, DTOs, DTO → domain mappers, error mapping
data/repo/       OrgRepository (API), LeaveRepository (Room), EmployeeRepository, SessionRepository
data/local/      Room: AppDatabase, entities, DAOs, converters, mappers
data/model/      Domain models (Staff.kt is for API data)
data/mock/       Demo users and leave requests for the first launch
AppContainer     Manual DI: one database, one Retrofit client, one set of repositories per process
```

## Run

1. Build and install the app:

   ```bash
   ./gradlew installDebug
   ```

The API URL comes from `BuildConfig.API_BASE_URL`. The default is `http://10.0.2.2:4003/`, which is the host machine as seen from the emulator. To override it, for example for a phone on the same Wi‑Fi:

```bash
./gradlew installDebug -PapiBaseUrl=http://192.168.1.5:4003/
```


