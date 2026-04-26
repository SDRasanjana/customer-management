-- DML script with seed data for Customer Management

INSERT INTO customers (name, date_of_birth, nic_number)
VALUES
    ('Ayesha Perera', DATE '1992-04-15', '920415123V'),
    ('Nimal Silva', DATE '1988-11-03', '881103456V'),
    ('Kavindu Fernando', DATE '1997-07-21', '970721789V');

INSERT INTO customer_mobile_numbers (customer_id, mobile_number)
VALUES
    (1, '+94771234567'),
    (1, '+94779876543'),
    (2, '+94770001122'),
    (3, '+94775556677');

INSERT INTO customer_addresses (customer_id, address_line1, address_line2, city, country)
VALUES
    (1, '12 Lake Road', 'Apartment 4B', 'Colombo', 'Sri Lanka'),
    (2, '88 Temple Street', NULL, 'Kandy', 'Sri Lanka'),
    (3, '45 Beach Avenue', 'Near Clock Tower', 'Galle', 'Sri Lanka');

INSERT INTO customer_family_members (customer_id, family_member_id)
VALUES
    (1, 2),
    (2, 1),
    (1, 3),
    (3, 1);
