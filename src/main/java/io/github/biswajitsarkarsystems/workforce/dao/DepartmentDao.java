package io.github.biswajitsarkarsystems.workforce.dao;

import io.github.biswajitsarkarsystems.workforce.model.Department;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public interface DepartmentDao {

    Department insert(Connection conn, Department department) throws SQLException;

    Optional<Department> findById(Connection conn, long departmentId) throws SQLException;

    Optional<Department> findByCode(Connection conn, String deptCode) throws SQLException;

    List<Department> findAll(Connection conn) throws SQLException;

    boolean update(Connection conn, Department department) throws SQLException;

    boolean updateHeadEmployee(Connection conn, long departmentId, Long headEmployeeId) throws SQLException;

    boolean deleteById(Connection conn, long departmentId) throws SQLException;
}