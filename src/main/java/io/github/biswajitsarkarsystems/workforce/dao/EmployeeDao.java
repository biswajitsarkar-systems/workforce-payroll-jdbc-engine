package io.github.biswajitsarkarsystems.workforce.dao;

import io.github.biswajitsarkarsystems.workforce.model.Employee;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public interface EmployeeDao {

    Employee insert(Connection conn, Employee employee) throws SQLException;

    Optional<Employee> findById(Connection conn, long employeeId) throws SQLException;

    Optional<Employee> findByCode(Connection conn, String empCode) throws SQLException;

    List<Employee> findAll(Connection conn) throws SQLException;

    List<Employee> findAllActive(Connection conn) throws SQLException;

    List<Employee> findByDepartmentId(Connection conn, long departmentId) throws SQLException;

    boolean update(Connection conn, Employee employee) throws SQLException;

    boolean updateDepartmentAndManager(Connection conn, long employeeId, long newDepartmentId, Long newManagerId) throws SQLException;

    boolean updateStatus(Connection conn, long employeeId, Employee.EmploymentStatus status) throws SQLException;

    boolean deleteById(Connection conn, long employeeId) throws SQLException;
}