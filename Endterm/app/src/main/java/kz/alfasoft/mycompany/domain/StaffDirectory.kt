package kz.alfasoft.mycompany.domain

import kz.alfasoft.mycompany.domain.model.Department
import kz.alfasoft.mycompany.domain.model.Employee

data class DepartmentGroup(val department: Department, val employees: List<Employee>)

data class TreeRow(val employee: Employee, val depth: Int, val subordinatesCount: Int, val expanded: Boolean)

/** Чистая логика справочника: поиск, группировка по отделам и дерево подчинения. */
object StaffDirectory {
    private val byName = compareBy<Employee>({ it.lastName }, { it.firstName }, { it.id })

    fun matches(employee: Employee, query: String): Boolean {
        if (query.isBlank()) return true
        val q = query.trim().lowercase()
        return listOfNotNull(employee.fullName, employee.position, employee.email, employee.departmentName)
            .any { it.lowercase().contains(q) }
    }

    fun groupByDepartment(departments: List<Department>, employees: List<Employee>): List<DepartmentGroup> {
        val known = departments.associateBy { it.id }
        return employees
            .groupBy { it.departmentId }
            .map { (id, list) ->
                val department = known[id] ?: Department(id, list.first().departmentName, "", null, list.size)
                DepartmentGroup(department, list.sortedWith(byName))
            }
            .sortedBy { it.department.name }
    }

    fun childrenIndex(employees: List<Employee>): Map<Int?, List<Employee>> {
        val ids = employees.map { it.id }.toSet()
        return employees
            .groupBy { if (it.managerId in ids) it.managerId else null }
            .mapValues { (_, list) -> list.sortedWith(byName) }
    }

    /** Руководители сотрудника от корня дерева до прямого руководителя. */
    fun ancestors(employeeId: Int, employees: List<Employee>): List<Int> {
        val byId = employees.associateBy { it.id }
        val chain = ArrayDeque<Int>()
        val visited = mutableSetOf(employeeId)
        var current = byId[employeeId]?.managerId
        while (current != null && byId.containsKey(current) && visited.add(current)) {
            chain.addFirst(current)
            current = byId.getValue(current).managerId
        }
        return chain.toList()
    }

    /** Дерево в виде плоского списка строк с отступом; раскрыты только узлы из [expanded]. */
    fun flatten(employees: List<Employee>, expanded: Set<Int>): List<TreeRow> {
        val index = childrenIndex(employees)
        val rows = mutableListOf<TreeRow>()
        val visited = mutableSetOf<Int>()
        fun walk(parentId: Int?, depth: Int) {
            index[parentId].orEmpty().forEach { e ->
                if (!visited.add(e.id)) return@forEach
                val count = index[e.id].orEmpty().size
                val isExpanded = count > 0 && e.id in expanded
                rows += TreeRow(e, depth, count, isExpanded)
                if (isExpanded) walk(e.id, depth + 1)
            }
        }
        walk(null, 0)
        return rows
    }
}
