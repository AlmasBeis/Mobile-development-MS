package kz.alfasoft.mycompany.domain

import kz.alfasoft.mycompany.data.model.DepartmentGroup
import kz.alfasoft.mycompany.data.model.OrgDepartment
import kz.alfasoft.mycompany.data.model.StaffMember

data class StaffRow(
    val member: StaffMember,
    val depth: Int,
    val subordinatesCount: Int,
    val expanded: Boolean,
)

object StaffDirectory {
    private val byName = compareBy<StaffMember>({ it.lastName }, { it.firstName }, { it.id })

    fun groupByDepartment(departments: List<OrgDepartment>, employees: List<StaffMember>): List<DepartmentGroup> {
        val known = departments.associateBy { it.id }
        val (inKnown, orphans) = employees.partition { it.departmentId in known }
        val groups = inKnown
            .groupBy { known.getValue(it.departmentId) }
            .map { (department, list) -> DepartmentGroup(department, list.sortedWith(byName)) }
            .sortedBy { it.department.name }
        return if (orphans.isEmpty()) groups
        else groups + DepartmentGroup(OrgDepartment(id = -1, name = "Без отдела"), orphans.sortedWith(byName))
    }

    fun childrenIndex(employees: List<StaffMember>): Map<Int?, List<StaffMember>> {
        val ids = employees.map { it.id }.toSet()
        return employees
            .groupBy { if (it.managerId in ids) it.managerId else null }
            .mapValues { (_, list) -> list.sortedWith(byName) }
    }

    fun ancestors(employeeId: Int, employees: List<StaffMember>): List<Int> {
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

    fun nodesWithSubordinates(employees: List<StaffMember>): Set<Int> =
        employees.mapNotNull { it.managerId }.toSet() intersect employees.map { it.id }.toSet()

    fun flatten(employees: List<StaffMember>, expanded: Set<Int>): List<StaffRow> {
        val index = childrenIndex(employees)
        val rows = mutableListOf<StaffRow>()
        val visited = mutableSetOf<Int>()
        fun walk(parentId: Int?, depth: Int) {
            index[parentId].orEmpty().forEach { member ->
                if (!visited.add(member.id)) return@forEach
                val count = index[member.id].orEmpty().size
                val isExpanded = count > 0 && member.id in expanded
                rows += StaffRow(member, depth, count, isExpanded)
                if (isExpanded) walk(member.id, depth + 1)
            }
        }
        walk(null, 0)
        return rows
    }
}
