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

public class EmployeeService {

    private final TransactionManager txManager;
    private final EmployeeDao employeeDao;
    private final DepartmentDao departmentDao;

    public EmployeeService(TransactionManager txManager, EmployeeDao employeeDao, DepartmentDao departmentDao) {
        this.txManager = Objects.requireNonNull(txManager);
        this.employeeDao = Objects.requireNonNull(employeeDao);
        this.departmentDao = Objects.requireNonNull(departmentDao);
    }

    public Employee createEmployee(Employee employee) {
        validateEmployee(employee);
        return txManager.executeInTransaction(conn -> {
            departmentDao.findById(conn, employee.getDepartmentId())
                    .orElseThrow(() -> new EntityNotFoundException("Department not found: " + employee.getDepartmentId()));
            if (employee.getManagerId() != null) {
                employeeDao.findById(conn, employee.getManagerId())
                        .orElseThrow(() -> new EntityNotFoundException("Manager not found: " + employee.getManagerId()));
            }
            return employeeDao.insert(conn, employee);
        });
    }

    /**
     * Atomically onboards an employee and optionally promotes them to department head.
     * If head assignment fails, the newly inserted employee is rolled back cleanly.
     */
    public Employee onboardEmployee(Employee employee, boolean assignAsDepartmentHead) {
        validateEmployee(employee);
        return txManager.executeInTransaction(conn -> {
            departmentDao.findById(conn, employee.getDepartmentId())
                    .orElseThrow(() -> new EntityNotFoundException("Department not found: " + employee.getDepartmentId()));
            Employee saved = employeeDao.insert(conn, employee);
            if (assignAsDepartmentHead) {
                if (saved.getEmploymentStatus() != Employee.EmploymentStatus.ACTIVE) {
                    throw new ValidationException("Only an ACTIVE employee can be promoted to department head.");
                }
                departmentDao.updateHeadEmployee(conn, saved.getDepartmentId(), saved.getEmployeeId());
            }
            return saved;
        });
    }

    public Employee getById(long employeeId) {
        return txManager.executeReadOnly(conn ->
                employeeDao.findById(conn, employeeId)
                        .orElseThrow(() -> new EntityNotFoundException("Employee not found: " + employeeId))
        );
    }

    public Employee getByCode(String empCode) {
        return txManager.executeReadOnly(conn ->
                employeeDao.findByCode(conn, empCode)
                        .orElseThrow(() -> new EntityNotFoundException("Employee not found with code: " + empCode))
        );
    }

    public List<Employee> listAll() {
        return txManager.executeReadOnly(employeeDao::findAll);
    }

    public List<Employee> listByDepartment(long departmentId) {
        return txManager.executeReadOnly(conn -> employeeDao.findByDepartmentId(conn, departmentId));
    }

    public void updateEmployee(Employee employee) {
        if (employee.getEmployeeId() == null) {
            throw new ValidationException("Employee ID is required for update.");
        }
        validateEmployee(employee);
        if (Objects.equals(employee.getEmployeeId(), employee.getManagerId())) {
            throw new ValidationException("An employee cannot be their own manager.");
        }
        txManager.executeInTransaction(conn -> {
            boolean updated = employeeDao.update(conn, employee);
            if (!updated) {
                throw new EntityNotFoundException("Employee not found: " + employee.getEmployeeId());
            }
            return null;
        });
    }

    /**
     * Multi-table ACID transfer: clears old department head pointer if needed,
     * validates target department/manager, and updates the employee atomically.
     */
    public void transferEmployee(long employeeId, long targetDepartmentId, Long newManagerId) {
        if (newManagerId != null && newManagerId == employeeId) {
            throw new ValidationException("An employee cannot be assigned as their own manager.");
        }

        txManager.executeInTransaction(conn -> {
            Employee existing = employeeDao.findById(conn, employeeId)
                    .orElseThrow(() -> new EntityNotFoundException("Employee not found: " + employeeId));
            Department targetDept = departmentDao.findById(conn, targetDepartmentId)
                    .orElseThrow(() -> new EntityNotFoundException("Target department not found: " + targetDepartmentId));

            if (newManagerId != null) {
                employeeDao.findById(conn, newManagerId)
                        .orElseThrow(() -> new EntityNotFoundException("Target manager not found: " + newManagerId));
            }

            if (!Objects.equals(existing.getDepartmentId(), targetDept.getDepartmentId())) {
                Department oldDept = departmentDao.findById(conn, existing.getDepartmentId()).orElse(null);
                if (oldDept != null && Objects.equals(oldDept.getHeadEmployeeId(), employeeId)) {
                    departmentDao.updateHeadEmployee(conn, oldDept.getDepartmentId(), null);
                }
            }

            employeeDao.updateDepartmentAndManager(conn, employeeId, targetDepartmentId, newManagerId);
            return null;
        });
    }

    public void updateStatus(long employeeId, Employee.EmploymentStatus status) {
        txManager.executeInTransaction(conn -> {
            boolean updated = employeeDao.updateStatus(conn, employeeId, status);
            if (!updated) {
                throw new EntityNotFoundException("Employee not found: " + employeeId);
            }
            return null;
        });
    }

    public void deleteEmployee(long employeeId) {
        txManager.executeInTransaction(conn -> {
            boolean deleted = employeeDao.deleteById(conn, employeeId);
            if (!deleted) {
                throw new EntityNotFoundException("Employee not found: " + employeeId);
            }
            return null;
        });
    }

    private static void validateEmployee(Employee emp) {
        if (emp == null) {
            throw new ValidationException("Employee must not be null.");
        }
        if (emp.getEmpCode() == null || emp.getEmpCode().isBlank()) {
            throw new ValidationException("Employee code is required.");
        }
        if (emp.getEmail() == null || !emp.getEmail().contains("@")) {
            throw new ValidationException("A valid email address is required.");
        }
        if (emp.getBaseMonthlySalary() == null || emp.getBaseMonthlySalary().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ValidationException("Base monthly salary must be strictly positive.");
        }
        if (emp.getDepartmentId() == null) {
            throw new ValidationException("Department ID is required.");
        }
    }
}