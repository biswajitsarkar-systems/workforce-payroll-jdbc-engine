package io.github.biswajitsarkarsystems.workforce.service;

import io.github.biswajitsarkarsystems.workforce.dao.DepartmentDao;
import io.github.biswajitsarkarsystems.workforce.dao.EmployeeDao;
import io.github.biswajitsarkarsystems.workforce.exception.EntityNotFoundException;
import io.github.biswajitsarkarsystems.workforce.exception.ValidationException;
import io.github.biswajitsarkarsystems.workforce.model.Department;
import io.github.biswajitsarkarsystems.workforce.model.Employee;
import io.github.biswajitsarkarsystems.workforce.tx.TransactionManager;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

public class DepartmentService {

    private final TransactionManager txManager;
    private final DepartmentDao departmentDao;
    private final EmployeeDao employeeDao;

    public DepartmentService(TransactionManager txManager, DepartmentDao departmentDao, EmployeeDao employeeDao) {
        this.txManager = Objects.requireNonNull(txManager);
        this.departmentDao = Objects.requireNonNull(departmentDao);
        this.employeeDao = Objects.requireNonNull(employeeDao);
    }

    public Department createDepartment(Department department) {
        validateDepartment(department);
        return txManager.executeInTransaction(conn -> departmentDao.insert(conn, department));
    }

    public Department getById(long departmentId) {
        return txManager.executeReadOnly(conn ->
                departmentDao.findById(conn, departmentId)
                        .orElseThrow(() -> new EntityNotFoundException("Department not found with id: " + departmentId))
        );
    }

    public Department getByCode(String deptCode) {
        return txManager.executeReadOnly(conn ->
                departmentDao.findByCode(conn, deptCode)
                        .orElseThrow(() -> new EntityNotFoundException("Department not found with code: " + deptCode))
        );
    }

    public List<Department> listAll() {
        return txManager.executeReadOnly(departmentDao::findAll);
    }

    public void updateDepartment(Department department) {
        if (department.getDepartmentId() == null) {
            throw new ValidationException("Department ID is required for update.");
        }
        validateDepartment(department);
        txManager.executeInTransaction(conn -> {
            boolean updated = departmentDao.update(conn, department);
            if (!updated) {
                throw new EntityNotFoundException("Department not found with id: " + department.getDepartmentId());
            }
            return null;
        });
    }

    /**
     * Atomically assigns an active employee as head of their own department.
     */
    public void assignDepartmentHead(long departmentId, long employeeId) {
        txManager.executeInTransaction(conn -> {
            Department dept = departmentDao.findById(conn, departmentId)
                    .orElseThrow(() -> new EntityNotFoundException("Department not found: " + departmentId));
            Employee emp = employeeDao.findById(conn, employeeId)
                    .orElseThrow(() -> new EntityNotFoundException("Employee not found: " + employeeId));

            if (!Objects.equals(emp.getDepartmentId(), dept.getDepartmentId())) {
                throw new ValidationException(
                        "Employee " + emp.getEmpCode() + " does not belong to department " + dept.getDeptCode()
                );
            }
            if (emp.getEmploymentStatus() != Employee.EmploymentStatus.ACTIVE) {
                throw new ValidationException("Only an ACTIVE employee can be assigned as department head.");
            }
            departmentDao.updateHeadEmployee(conn, departmentId, employeeId);
            return null;
        });
    }

    public void deleteDepartment(long departmentId) {
        txManager.executeInTransaction(conn -> {
            boolean deleted = departmentDao.deleteById(conn, departmentId);
            if (!deleted) {
                throw new EntityNotFoundException("Department not found with id: " + departmentId);
            }
            return null;
        });
    }

    private static void validateDepartment(Department dept) {
        if (dept == null) {
            throw new ValidationException("Department must not be null.");
        }
        if (dept.getDeptCode() == null || dept.getDeptCode().isBlank()) {
            throw new ValidationException("Department code is required.");
        }
        if (dept.getDeptName() == null || dept.getDeptName().isBlank()) {
            throw new ValidationException("Department name is required.");
        }
        if (dept.getAnnualBudget() == null || dept.getAnnualBudget().compareTo(BigDecimal.ZERO) < 0) {
            throw new ValidationException("Annual budget must be zero or positive.");
        }
    }
}