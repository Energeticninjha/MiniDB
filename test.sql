CREATE TABLE accounts (id INT PRIMARY KEY, balance INT, name VARCHAR(50));
INSERT INTO accounts VALUES (1, 1000, 'Alice');
INSERT INTO accounts VALUES (2, 1500, 'Bob');
UPDATE accounts SET balance = balance - 300 WHERE id = 1;
SELECT COUNT(*), SUM(balance), AVG(balance) FROM accounts;
SELECT name, balance FROM accounts ORDER BY balance DESC;
.exit
