CREATE DATABASE IF NOT EXISTS workforce_payroll
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

CREATE DATABASE IF NOT EXISTS workforce_payroll_test
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

GRANT ALL PRIVILEGES ON workforce_payroll.* TO 'workforce_user'@'%';
GRANT ALL PRIVILEGES ON workforce_payroll_test.* TO 'workforce_user'@'%';
FLUSH PRIVILEGES;