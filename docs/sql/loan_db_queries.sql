create database loan_db;
use loan_db;
select * from customer_profiles;
select * from loan_products;
select * from users;
select * from refresh_tokens;
select * from loan_applications;
update users set role='OFFICER' where username='officer1';
SET FOREIGN_KEY_CHECKS = 0;

delete from users where id=2;
SET FOREIGN_KEY_CHECKS = 1
select * FROM refresh_tokens WHERE user_id NOT IN (SELECT id FROM users);
SET SQL_SAFE_UPDATES = 0;
DELETE FROM refresh_tokens
WHERE user_id NOT IN (SELECT id FROM users);
SET SQL_SAFE_UPDATES = 1;
SHOW INDEX FROM refresh_tokens;
show tables;
SET FOREIGN_KEY_CHECKS = 0;

TRUNCATE TABLE refresh_tokens;
TRUNCATE TABLE loan_applications;
TRUNCATE TABLE customer_profiles;
TRUNCATE TABLE loan_products;
TRUNCATE TABLE users;
-- ...one line per table from SHOW TABLES
delete from users where id =2;
SET FOREIGN_KEY_CHECKS = 1;
select * from customer_profiles;
select * from  loan_applications;
DELETE FROM users;
ALTER TABLE users AUTO_INCREMENT = 1;
select * from users;
update users set role='OFFICER' where username='Officer';
select * from loan_products;
DELETE FROM loan_products WHERE id = 5;
SELECT id, name FROM loan_products;
ALTER TABLE loan_products AUTO_INCREMENT = 3;
UPDATE loan_products SET interest_rate = 11.00, min_amount = 30000, max_amount = 300000,
  min_tenure_months = 6, max_tenure_months = 48, min_credit_score = 600 WHERE id = 2;
2