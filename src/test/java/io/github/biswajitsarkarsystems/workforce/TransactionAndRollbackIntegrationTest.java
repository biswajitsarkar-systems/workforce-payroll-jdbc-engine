package io.github.biswajitsarkarsystems.workforce;

import io.github.biswajitsarkarsystems.workforce.config.DataSourceProvider;
import io.github.biswajitsarkarsystems.workforce.dao.DepartmentDao;
import io.github.biswajitsarkarsystems.workforce.dao.EmployeeDao;
import io.github.biswajitsarkarsystems.workforce.dao.jdbc.JdbcDepartmentDao;
import io.github.biswajitsarkarsystems.workforce.dao.jdbc.JdbcEmployeeDao;
import io.github.biswajitsarkarsystems.workforce.exception.DuplicateRecordException;
import io.github.biswajitsarkarsystems.workforce.exception.ReferentialIntegrityException;
import io.github.biswajitsarkarsystems.workforce.exception.ValidationException;
import io.github.biswajitsarkarsystems.workforce.model.Department;
import io.github.biswajitsarkarsystems.workforce.model.Employee;
import io.github.biswajitsarkarsystems.workforce.service.DepartmentService;
import io.github.biswajitsarkarsystems.workforce.service.EmployeeService;
import io.github.biswajitsarkarsystems.workforce.support.DatabaseTestSupport;
import io.github.biswajitsarkarsystems.workforce.tx.TransactionManager;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TransactionAndRollbackIntegrationTest {

    private static DataSourceProvider pool;
    private static TransactionManager txManager;
    private static DepartmentDao departmentDao;
    private static EmployeeDao employeeDao;
    private static DepartmentService departmentService;
    private static EmployeeService employeeService;

    @BeforeAll
    static void initPool() {
        pool = DatabaseTestSupport.createTestPool();
        txManager = new TransactionManager(pool.getDataSource());
        departmentDao = new JdbcDepartmentDao();
        employeeDao = new JdbcEmployeeDao();
        departmentService = new DepartmentService(txManager, departmentDao, employeeDao);
        employeeService = new EmployeeService(txManager, employeeDao, departmentDao);
    }

    @AfterAll
    static void closePool() {
        if (pool != null) {
            pool.close();
        }
    }

    @BeforeEach
    void resetDb() {
        DatabaseTestSupport.resetSchemaAndSeed(pool);
    }

    @Test
    void onboardEmployeeShouldRollbackInsertWhenHeadPromotionFails() {
        Department rnd = departmentService.getByCode("RND");
        Employee terminatedCandidate = new Employee(
                "EMP-9901", "Test", "Rollback", "rollback@workforce.io",
                "Security Lead", LocalDate.of(2026, 12, 1),
                new BigDecimal("150000.00"), rnd.getDepartmentId(), null
        );
        terminatedCandidate.setEmploymentStatus(Employee.EmploymentStatus.TERMINATED);

        assertThrows(ValidationException.class,
                () -> employeeService.onboardEmployee(terminatedCandidate, true));

        // Verify the INSERT performed earlier inside the same transaction was rolled back
        boolean exists = txManager.executeReadOnly(conn -> employeeDao.findByCode(conn, "EMP-9901").isPresent());
        assertEquals(false, exists);
        assertNull(departmentService.getByCode("RND").getHeadEmployeeId());
    }

    @Test
    void transferDepartmentHeadShouldClearOldHeadAndMoveAtomically() {
        Employee priya = employeeService.getByCode("EMP-1002");
        Department eng = departmentService.getByCode("ENG");
        Department rnd = departmentService.getByCode("RND");
        assertEquals(priya.getEmployeeId(), eng.getHeadEmployeeId());

        employeeService.transferEmployee(priya.getEmployeeId(), rnd.getDepartmentId(), priya.getManagerId());

        Department updatedEng = departmentService.getByCode("ENG");
        Employee updatedPriya = employeeService.getByCode("EMP-1002");
        assertNull(updatedEng.getHeadEmployeeId());
        assertEquals(rnd.getDepartmentId(), updatedPriya.getDepartmentId());
    }

    @Test
    void manualTransactionShouldRollbackEarlierUpdateWhenLaterInsertFails() {
        Department eng = departmentService.getByCode("ENG");
        Long originalHeadId = eng.getHeadEmployeeId();
        assertNotNull(originalHeadId);

        assertThrows(DuplicateRecordException.class, () ->
                txManager.executeInTransaction(conn -> {
                    // Step 1 succeeds inside tx
                    departmentDao.updateHeadEmployee(conn, eng.getDepartmentId(), null);

                    // Step 2 violates UNIQUE(emp_code) -> forces full rollback
                    Employee duplicate = new Employee(
                            "EMP-1001", "Dup", "User", "dup.unique@workforce.io",
                            "Engineer", LocalDate.of(2026, 12, 1),
                            new BigDecimal("90000.00"), eng.getDepartmentId(), null
                    );
                    employeeDao.insert(conn, duplicate);
                    return null;
                })
        );

        // Verify Step 1 was completely rolled back
        assertEquals(originalHeadId, departmentService.getByCode("ENG").getHeadEmployeeId());
    }

    @Test
    void selfManagerShouldBeBlockedByMySqlTrigger() {
        Employee kabir = employeeService.getByCode("EMP-1006");

        ValidationException ex = assertThrows(ValidationException.class, () ->
                txManager.executeInTransaction(conn ->
                        employeeDao.updateDepartmentAndManager(
                                conn, kabir.getEmployeeId(), kabir.getDepartmentId(), kabir.getEmployeeId()
                        )
                )
        );
        assertTrue(ex.getMessage().toLowerCase().contains("own manager"));
    }

    @Test
    void deletingDepartmentWithEmployeesShouldThrowReferentialIntegrity() {
        Department eng = departmentService.getByCode("ENG");
        assertThrows(ReferentialIntegrityException.class,
                () -> departmentService.deleteDepartment(eng.getDepartmentId()));
    }
}