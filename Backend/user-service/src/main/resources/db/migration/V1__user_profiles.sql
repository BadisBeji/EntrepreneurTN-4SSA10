CREATE TABLE user_profiles (
    user_id VARCHAR(36) PRIMARY KEY,
    phone VARCHAR(30),
    company VARCHAR(150),
    region VARCHAR(100),
    bio VARCHAR(500),
    updated_at TIMESTAMP NOT NULL
);
