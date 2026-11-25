CREATE TABLE products (
    id VARCHAR(100) NOT NULL,
    name VARCHAR(200) NOT NULL,
    price DECIMAL(12, 2) NOT NULL,
    category VARCHAR(100) NOT NULL,
    PRIMARY KEY (id)
);

INSERT INTO products (id, name, price, category) VALUES
    ('p-1', 'Laptop', 1200.00, 'Electronics'),
    ('p-2', 'Mouse', 35.00, 'Accessories'),
    ('p-3', 'Keyboard', 85.00, 'Accessories');
