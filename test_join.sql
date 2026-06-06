CREATE TABLE users (id INT PRIMARY KEY, name VARCHAR(50));
CREATE TABLE orders (order_id INT PRIMARY KEY, user_id INT, amount INT);
INSERT INTO users VALUES (1, 'Alice');
INSERT INTO users VALUES (2, 'Bob');
INSERT INTO orders VALUES (101, 1, 500);
INSERT INTO orders VALUES (102, 1, 200);
INSERT INTO orders VALUES (103, 2, 900);
SELECT * FROM users JOIN orders ON users.id = orders.user_id WHERE orders.amount > 300;
.exit
