-- Local development only. Creates one schema and one user per module (each user can reach only
-- its own schema) and the Debezium CDC user. application.yml (crateo.db.modules) uses these users.
-- Passwords are local defaults; production credentials live in AWS Secrets Manager.

CREATE DATABASE IF NOT EXISTS crateo_auth          CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS crateo_customer      CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS crateo_order         CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS crateo_inventory     CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS crateo_txn           CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS crateo_report        CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS crateo_ai            CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS crateo_notification  CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS crateo_verification  CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS crateo_storage       CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE USER IF NOT EXISTS 'crateo_auth'@'%'         IDENTIFIED BY 'crateo_auth_local';
CREATE USER IF NOT EXISTS 'crateo_customer'@'%'     IDENTIFIED BY 'crateo_customer_local';
CREATE USER IF NOT EXISTS 'crateo_order'@'%'        IDENTIFIED BY 'crateo_order_local';
CREATE USER IF NOT EXISTS 'crateo_inventory'@'%'    IDENTIFIED BY 'crateo_inventory_local';
CREATE USER IF NOT EXISTS 'crateo_txn'@'%'          IDENTIFIED BY 'crateo_txn_local';
CREATE USER IF NOT EXISTS 'crateo_report'@'%'       IDENTIFIED BY 'crateo_report_local';
CREATE USER IF NOT EXISTS 'crateo_ai'@'%'           IDENTIFIED BY 'crateo_ai_local';
CREATE USER IF NOT EXISTS 'crateo_notification'@'%' IDENTIFIED BY 'crateo_notification_local';
CREATE USER IF NOT EXISTS 'crateo_verification'@'%' IDENTIFIED BY 'crateo_verification_local';
CREATE USER IF NOT EXISTS 'crateo_storage'@'%'      IDENTIFIED BY 'crateo_storage_local';

GRANT ALL PRIVILEGES ON crateo_auth.*         TO 'crateo_auth'@'%';
GRANT ALL PRIVILEGES ON crateo_customer.*     TO 'crateo_customer'@'%';
GRANT ALL PRIVILEGES ON crateo_order.*        TO 'crateo_order'@'%';
GRANT ALL PRIVILEGES ON crateo_inventory.*    TO 'crateo_inventory'@'%';
GRANT ALL PRIVILEGES ON crateo_txn.*          TO 'crateo_txn'@'%';
GRANT ALL PRIVILEGES ON crateo_report.*       TO 'crateo_report'@'%';
GRANT ALL PRIVILEGES ON crateo_ai.*           TO 'crateo_ai'@'%';
GRANT ALL PRIVILEGES ON crateo_notification.* TO 'crateo_notification'@'%';
GRANT ALL PRIVILEGES ON crateo_verification.* TO 'crateo_verification'@'%';
GRANT ALL PRIVILEGES ON crateo_storage.*      TO 'crateo_storage'@'%';

-- Debezium: reads the binlog for the outbox tables only.
CREATE USER IF NOT EXISTS 'debezium'@'%' IDENTIFIED BY 'debezium_local';
GRANT SELECT, RELOAD, SHOW DATABASES, REPLICATION SLAVE, REPLICATION CLIENT ON *.* TO 'debezium'@'%';

FLUSH PRIVILEGES;
